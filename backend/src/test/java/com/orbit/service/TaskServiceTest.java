package com.orbit.service;

import com.orbit.dto.request.CreateTaskRequest;
import com.orbit.dto.request.UpdateTaskStatusRequest;
import com.orbit.dto.response.TaskResponse;
import com.orbit.entity.Task;
import com.orbit.entity.User;
import com.orbit.exception.WipLimitExceededException;
import com.orbit.repository.TaskRepository;
import com.orbit.service.impl.TaskServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskOwnership ownership;

    @Mock
    private com.orbit.service.StreakService streakService;

    @Mock
    private com.orbit.repository.BoardRepository boardRepository;

    @Mock
    private com.orbit.service.BoardService boardService;

    @Mock
    private com.orbit.repository.TaskCaptureRepository captures;

    @Mock
    private com.orbit.repository.FocusSessionRepository focusSessionRepository;

    @Spy
    private com.orbit.service.engine.EnergyPrioritizationEngine energyPrioritizationEngine = new com.orbit.service.engine.EnergyPrioritizationEngine();

    @InjectMocks
    private TaskServiceImpl taskService;

    private User mockUser;
    private Task mockTask;

    @BeforeEach
    void setUp() {
        mockUser = User.builder()
            .id(UUID.randomUUID())
            .email("demo@orbit.app")
            .displayName("ADHD Explorer")
            .build();

        mockTask = Task.builder()
            .id(UUID.randomUUID())
            .user(mockUser)
            .title("Soạn thảo slide bài tập lớn")
            .description("Làm 10 slide cho đồ án")
            .status(Task.TaskStatus.TODO)
            .energyRequired(Task.EnergyRequirement.MEDIUM)
            .urgency(Task.UrgencyLevel.HIGH)
            .estimatedMinutes(30)
            .createdAt(Instant.now())
            .build();
    }

    @Test
    @DisplayName("Tạo mới nhiệm vụ thành công vào cột Backlog")
    void createTask_Success() {
        CreateTaskRequest request = new CreateTaskRequest(
            "Soạn thảo slide bài tập lớn",
            "Làm 10 slide",
            Task.EnergyRequirement.HIGH,
            30,
            Task.UrgencyLevel.HIGH,
            mockUser.getId()
        );

        when(ownership.account()).thenReturn(mockUser);
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task t = invocation.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });

        TaskResponse response = taskService.createTask(request);

        assertThat(response).isNotNull();
        assertThat(response.title()).isEqualTo("Soạn thảo slide bài tập lớn");
        assertThat(response.status()).isEqualTo(Task.TaskStatus.BACKLOG);
        verify(taskRepository, times(1)).save(any(Task.class));
    }

    @Test
    @DisplayName("Chuyển trạng thái sang DOING thành công khi chưa có task nào đang làm (WIP = 0)")
    void updateTaskStatus_Doing_Success() {
        UpdateTaskStatusRequest request = new UpdateTaskStatusRequest(Task.TaskStatus.DOING);

        when(ownership.requireForUpdate(mockTask.getId())).thenReturn(mockTask);
        when(taskRepository.countByUserIdAndStatus(mockUser.getId(), Task.TaskStatus.DOING)).thenReturn(0L);
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = taskService.updateTaskStatus(mockTask.getId(), request);

        assertThat(response.status()).isEqualTo(Task.TaskStatus.DOING);
        verify(taskRepository, times(1)).save(mockTask);
    }

    @Test
    @DisplayName("Ném WipLimitExceededException khi cố tình chuyển task thứ 2 sang DOING (WIP >= 1)")
    void updateTaskStatus_Doing_ThrowsWipLimitExceededException() {
        UpdateTaskStatusRequest request = new UpdateTaskStatusRequest(Task.TaskStatus.DOING);

        when(ownership.requireForUpdate(mockTask.getId())).thenReturn(mockTask);
        when(taskRepository.countByUserIdAndStatus(mockUser.getId(), Task.TaskStatus.DOING)).thenReturn(1L);

        assertThatThrownBy(() -> taskService.updateTaskStatus(mockTask.getId(), request))
            .isInstanceOf(WipLimitExceededException.class)
            .hasMessageContaining("Đơn nhiệm là siêu năng lực của bạn");

        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    @DisplayName("Chuyển trạng thái sang DONE sẽ cập nhật completedAt")
    void updateTaskStatus_Done_SetsCompletedAt() {
        UpdateTaskStatusRequest request = new UpdateTaskStatusRequest(Task.TaskStatus.DONE);

        when(ownership.requireForUpdate(mockTask.getId())).thenReturn(mockTask);
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = taskService.updateTaskStatus(mockTask.getId(), request);

        assertThat(response.status()).isEqualTo(Task.TaskStatus.DONE);
        assertThat(response.completedAt()).isNotNull();
        verify(streakService, times(1)).recordActivity(mockUser.getId(), 10);
    }

    @Test
    @DisplayName("Edge Case 05: Dán văn bản cực dài (>255 ký tự) -> Tự động cắt <= 100 ký tự làm Title, phần còn lại đưa vào Description")
    void createTask_LongTitle_AutoSplitsTitleAndPrependDescription() {
        String longText = "Nghiên cứu kiến trúc vi dịch vụ và xử lý nhận thức ADHD: " +
                "Đây là một đoạn ghi chú cực dài mà người dùng dán nhầm vào ô tiêu đề Instant Capture. " +
                "Nội dung này bao gồm nhiều phân tích chi tiết về tâm lý học, phản ứng dopamine, và cách giảm tải nhận thức cho người dùng.";

        CreateTaskRequest request = new CreateTaskRequest(
                longText,
                "Ghi chú bổ sung ban đầu",
                Task.EnergyRequirement.HIGH,
                60,
                Task.UrgencyLevel.HIGH,
                mockUser.getId()
        );

        when(ownership.account()).thenReturn(mockUser);
        when(taskRepository.save(any(Task.class))).thenAnswer(i -> {
            Task t = i.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });

        TaskResponse response = taskService.createTask(request);

        assertThat(response).isNotNull();
        // Tiêu đề được cắt gọn gàng <= 100 ký tự
        assertThat(response.title().length()).isLessThanOrEqualTo(100);
        assertThat(response.title()).contains("Nghiên cứu kiến trúc");
        // Phần còn lại được đưa vào description
        assertThat(response.description()).contains("dán nhầm vào ô tiêu đề Instant Capture");
        assertThat(response.description()).contains("Ghi chú bổ sung ban đầu");
    }

    @Test
    @DisplayName("Edge Case 10: Chuyển task từ DONE ngược về TODO -> Giữ nguyên số điểm XP cũ (Zero Penalty)")
    void updateTaskStatus_DoneToTodo_PreservesXpWithoutPenalty() {
        mockTask.setStatus(Task.TaskStatus.DONE);
        mockTask.setCompletedAt(Instant.now());

        UpdateTaskStatusRequest request = new UpdateTaskStatusRequest(Task.TaskStatus.TODO);

        when(ownership.requireForUpdate(mockTask.getId())).thenReturn(mockTask);
        when(taskRepository.save(any(Task.class))).thenAnswer(i -> i.getArgument(0));

        TaskResponse response = taskService.updateTaskStatus(mockTask.getId(), request);

        assertThat(response.status()).isEqualTo(Task.TaskStatus.TODO);
        assertThat(response.completedAt()).isNull();

        // Đảm bảo không gọi trừ điểm hay phạt người dùng
        verify(streakService, never()).recordActivity(eq(mockUser.getId()), intThat(xp -> xp < 0));
    }

    @Test
    @DisplayName("Analysis Paralysis Rescue: Tự động chọn 1 task tối ưu nhất và trả về starter subtask < 5 phút")
    void recommendRescueTask_FindsOptimalTaskAndStarterSubtask() {
        Task lowTask = Task.builder()
                .id(UUID.randomUUID())
                .user(mockUser)
                .title("Dọn bàn làm việc")
                .energyRequired(Task.EnergyRequirement.LOW)
                .status(Task.TaskStatus.TODO)
                .estimatedMinutes(10)
                .build();

        Task highTask = Task.builder()
                .id(UUID.randomUUID())
                .user(mockUser)
                .title("Viết báo cáo chuyên đề lớn")
                .energyRequired(Task.EnergyRequirement.HIGH)
                .status(Task.TaskStatus.TODO)
                .estimatedMinutes(120)
                .build();

        when(ownership.account()).thenReturn(mockUser);
        when(taskRepository.findByUserIdOrderByPositionAsc(mockUser.getId())).thenReturn(java.util.List.of(lowTask, highTask));

        com.orbit.dto.request.RescueTaskRequest request = new com.orbit.dto.request.RescueTaskRequest(
                null,
                Task.EnergyRequirement.LOW,
                15
        );

        com.orbit.dto.response.RescueTaskResponse response = taskService.recommendRescueTask(request);

        assertThat(response).isNotNull();
        // Với User LOW và thời gian rảnh 15m, lowTask phải được chọn
        assertThat(response.task().id()).isEqualTo(lowTask.getId());
        assertThat(response.starterSubtask()).isNotNull();
        assertThat(response.starterSubtask().estimatedMinutes()).isLessThanOrEqualTo(5);
        assertThat(response.gentleEncouragement()).contains("Đừng nghĩ về toàn bộ nhiệm vụ to lớn");
    }

    @Test
    @DisplayName("Chuyển DONE -> TODO -> DONE không cộng trùng XP nhưng hoàn thành việc khác vẫn thưởng XP")
    void updateTaskStatus_RecompleteSameTaskDoesNotDuplicateXp() {
        when(ownership.requireForUpdate(mockTask.getId())).thenReturn(mockTask);
        when(taskRepository.save(any(Task.class))).thenAnswer(i -> i.getArgument(0));

        taskService.updateTaskStatus(mockTask.getId(), new UpdateTaskStatusRequest(Task.TaskStatus.DONE));
        taskService.updateTaskStatus(mockTask.getId(), new UpdateTaskStatusRequest(Task.TaskStatus.TODO));
        taskService.updateTaskStatus(mockTask.getId(), new UpdateTaskStatusRequest(Task.TaskStatus.DONE));

        verify(streakService, times(1)).recordActivity(mockUser.getId(), 10);

        Task secondTask = Task.builder()
            .id(UUID.randomUUID())
            .user(mockUser)
            .title("Việc hợp lệ khác")
            .status(Task.TaskStatus.TODO)
            .build();
        when(ownership.requireForUpdate(secondTask.getId())).thenReturn(secondTask);

        taskService.updateTaskStatus(secondTask.getId(), new UpdateTaskStatusRequest(Task.TaskStatus.DONE));
        verify(streakService, times(2)).recordActivity(mockUser.getId(), 10);
    }

    @Test
    @DisplayName("Task tạo từ bản cũ đã DONE (completionXpAwarded = null) khi mở lại rồi DONE lại không được thưởng trùng XP")
    void updateTaskStatus_LegacyDoneTaskReopenedDoesNotDuplicateXp() {
        mockTask.setStatus(Task.TaskStatus.DONE);
        mockTask.setCompletedAt(Instant.now());
        mockTask.setCompletionXpAwarded(null);

        when(ownership.requireForUpdate(mockTask.getId())).thenReturn(mockTask);
        when(taskRepository.save(any(Task.class))).thenAnswer(i -> i.getArgument(0));

        taskService.updateTaskStatus(mockTask.getId(), new UpdateTaskStatusRequest(Task.TaskStatus.TODO));
        taskService.updateTaskStatus(mockTask.getId(), new UpdateTaskStatusRequest(Task.TaskStatus.DONE));

        verify(streakService, never()).recordActivity(any(), anyInt());
    }
}
