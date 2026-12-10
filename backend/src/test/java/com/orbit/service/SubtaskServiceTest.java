package com.orbit.service;

import com.orbit.dto.request.BulkSubtasksRequest;
import com.orbit.dto.request.BulkSubtasksRequest.SubtaskItemRequest;
import com.orbit.dto.response.SubtaskResponse;
import com.orbit.dto.response.TaskResponse;
import com.orbit.entity.Subtask;
import com.orbit.entity.Task;
import com.orbit.entity.User;
import com.orbit.exception.InvalidInputException;
import com.orbit.repository.SubtaskRepository;
import com.orbit.repository.TaskRepository;
import com.orbit.service.impl.SubtaskServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubtaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskOwnership ownership;

    @Mock
    private SubtaskRepository subtaskRepository;

    @Mock
    private com.orbit.service.StreakService streakService;

    @InjectMocks
    private SubtaskServiceImpl subtaskService;

    private Task testTask;
    private UUID taskId;

    @BeforeEach
    void setUp() {
        taskId = UUID.randomUUID();
        User testUser = User.builder().id(UUID.randomUUID()).email("demo@orbit.app").displayName("Test User").build();
        testTask = Task.builder()
                .id(taskId)
                .user(testUser)
                .title("Làm đồ án tốt nghiệp Spring AI")
                .subtasks(new ArrayList<>())
                .build();
    }

    @Test
    @DisplayName("Bulk Save: Lưu hàng loạt các vi bước vào DB và cập nhật số lượng subtasks của Task")
    void shouldSaveBulkSubtasksSuccessfully() {
        when(ownership.requireForUpdate(taskId)).thenReturn(testTask);
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BulkSubtasksRequest request = new BulkSubtasksRequest(List.of(
                new SubtaskItemRequest("Mở file tài liệu đề cương", 4, Task.EnergyRequirement.LOW, 1, false),
                new SubtaskItemRequest("Phác thảo sơ đồ lớp", 15, Task.EnergyRequirement.MEDIUM, 2, false),
                new SubtaskItemRequest("Viết mã nguồn entity", 20, Task.EnergyRequirement.HIGH, 3, false)
        ));

        TaskResponse response = subtaskService.saveBulkSubtasks(taskId, request);

        assertThat(response).isNotNull();
        assertThat(response.subtaskCount()).isEqualTo(3);
        assertThat(response.completedSubtaskCount()).isEqualTo(0);
        assertThat(testTask.getSubtasks()).hasSize(3);
        assertThat(testTask.getSubtasks().get(0).getTitle()).isEqualTo("Mở file tài liệu đề cương");

        verify(taskRepository, times(1)).saveAndFlush(testTask);
    }

    @Test
    @DisplayName("Toggle Subtask: Đánh dấu vi bước sang hoàn thành và cập nhật completedAt")
    void shouldToggleSubtaskToCompleted() {
        UUID subtaskId = UUID.randomUUID();
        Subtask subtask = Subtask.builder()
                .id(subtaskId)
                .task(testTask)
                .title("Uống một ngụm nước để lấy năng lượng")
                .isCompleted(false)
                .build();

        org.mockito.Mockito.lenient().when(ownership.requireForUpdate(taskId)).thenReturn(testTask);
        when(subtaskRepository.findByIdAndTaskId(subtaskId, taskId)).thenReturn(Optional.of(subtask));
        when(subtaskRepository.save(any(Subtask.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SubtaskResponse response = subtaskService.toggleSubtask(taskId, subtaskId);

        assertThat(response.isCompleted()).isTrue();
        assertThat(response.completedAt()).isNotNull();

        // Toggle lại lần 2 -> chuyển về chưa hoàn thành
        SubtaskResponse response2 = subtaskService.toggleSubtask(taskId, subtaskId);
        assertThat(response2.isCompleted()).isFalse();
        assertThat(response2.completedAt()).isNull();
    }

    @Test
    @DisplayName("Get Subtasks: Lấy danh sách subtasks theo thứ tự stepOrder")
    void shouldGetSubtasksOrdered() {
        when(subtaskRepository.findByTaskIdOrderByStepOrderAsc(taskId)).thenReturn(List.of(
                Subtask.builder().id(UUID.randomUUID()).task(testTask).title("Bước 1").stepOrder(1).build(),
                Subtask.builder().id(UUID.randomUUID()).task(testTask).title("Bước 2").stepOrder(2).build()
        ));

        List<SubtaskResponse> subtasks = subtaskService.getSubtasksByTaskId(taskId);

        assertThat(subtasks).hasSize(2);
        assertThat(subtasks.get(0).title()).isEqualTo("Bước 1");
        assertThat(subtasks.get(1).title()).isEqualTo("Bước 2");
    }

    @Test
    @DisplayName("Toggle Subtask nhiều lần chỉ thưởng +5 XP một lần; bước khác và dữ liệu bản cũ được xử lý đúng")
    void shouldNotDuplicateSubtaskXpAcrossUntoggleAndLegacyRows() {
        UUID firstId = UUID.randomUUID();
        Subtask first = Subtask.builder()
                .id(firstId)
                .task(testTask)
                .title("Bước 1")
                .isCompleted(false)
                .build();
        UUID legacyId = UUID.randomUUID();
        Subtask legacyCompleted = Subtask.builder()
                .id(legacyId)
                .task(testTask)
                .title("Bước cũ đã xong")
                .isCompleted(true)
                .completionXpAwarded(null)
                .build();
        UUID secondId = UUID.randomUUID();
        Subtask second = Subtask.builder()
                .id(secondId)
                .task(testTask)
                .title("Bước 2")
                .isCompleted(false)
                .build();

        org.mockito.Mockito.lenient().when(ownership.requireForUpdate(taskId)).thenReturn(testTask);
        when(subtaskRepository.findByIdAndTaskId(firstId, taskId)).thenReturn(Optional.of(first));
        org.mockito.Mockito.lenient().when(ownership.requireForUpdate(taskId)).thenReturn(testTask);
        when(subtaskRepository.findByIdAndTaskId(legacyId, taskId)).thenReturn(Optional.of(legacyCompleted));
        org.mockito.Mockito.lenient().when(ownership.requireForUpdate(taskId)).thenReturn(testTask);
        when(subtaskRepository.findByIdAndTaskId(secondId, taskId)).thenReturn(Optional.of(second));
        when(subtaskRepository.save(any(Subtask.class))).thenAnswer(invocation -> invocation.getArgument(0));

        subtaskService.toggleSubtask(taskId, firstId);
        subtaskService.toggleSubtask(taskId, firstId);
        subtaskService.toggleSubtask(taskId, firstId);
        verify(streakService, times(1)).recordActivity(testTask.getUser().getId(), 5);

        subtaskService.toggleSubtask(taskId, legacyId);
        subtaskService.toggleSubtask(taskId, legacyId);
        verify(streakService, times(1)).recordActivity(testTask.getUser().getId(), 5);

        subtaskService.toggleSubtask(taskId, secondId);
        verify(streakService, times(2)).recordActivity(testTask.getUser().getId(), 5);
    }

    @Test
    @DisplayName("Bulk Save giữ nguyên ID, completedAt cũ và cờ completionXpAwarded cho các bước còn lại")
    void saveBulkSubtasksPreservesExistingIdsTimestampsAndXpFlag() {
        UUID oldCompletedId = UUID.randomUUID();
        Instant tenDaysAgo = Instant.now().minus(10, ChronoUnit.DAYS);
        Subtask oldCompleted = Subtask.builder()
                .id(oldCompletedId)
                .task(testTask)
                .title("Bước từ tuần trước")
                .estimatedMinutes(3)
                .energyLevel(Task.EnergyRequirement.LOW)
                .stepOrder(1)
                .isCompleted(true)
                .completedAt(tenDaysAgo)
                .completionXpAwarded(true)
                .build();

        UUID uncheckedAwardedId = UUID.randomUUID();
        Subtask uncheckedAwarded = Subtask.builder()
                .id(uncheckedAwardedId)
                .task(testTask)
                .title("Bước đã từng nhận XP")
                .estimatedMinutes(5)
                .energyLevel(Task.EnergyRequirement.MEDIUM)
                .stepOrder(2)
                .isCompleted(false)
                .completedAt(null)
                .completionXpAwarded(true)
                .build();

        UUID removedId = UUID.randomUUID();
        Subtask removed = Subtask.builder()
                .id(removedId)
                .task(testTask)
                .title("Bước bị xóa")
                .estimatedMinutes(4)
                .stepOrder(3)
                .isCompleted(false)
                .build();

        testTask.getSubtasks().addAll(List.of(oldCompleted, uncheckedAwarded, removed));
        when(ownership.requireForUpdate(taskId)).thenReturn(testTask);
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BulkSubtasksRequest request = new BulkSubtasksRequest(List.of(
                new SubtaskItemRequest(oldCompletedId, "Bước từ tuần trước (đã sửa tên)", 4, Task.EnergyRequirement.LOW, 1, true),
                new SubtaskItemRequest(uncheckedAwardedId, "Bước đã từng nhận XP", 5, Task.EnergyRequirement.MEDIUM, 2, false),
                new SubtaskItemRequest(null, "Bước mới thêm", 8, Task.EnergyRequirement.LOW, 3, false)
        ));

        TaskResponse response = subtaskService.saveBulkSubtasks(taskId, request);

        assertThat(response.subtaskCount()).isEqualTo(3);
        assertThat(testTask.getSubtasks()).hasSize(3);
        assertThat(testTask.getSubtasks().get(0)).isSameAs(oldCompleted);
        assertThat(oldCompleted.getId()).isEqualTo(oldCompletedId);
        assertThat(oldCompleted.getCompletedAt()).isEqualTo(tenDaysAgo);
        assertThat(oldCompleted.getCompletionXpAwarded()).isTrue();
        assertThat(oldCompleted.getTitle()).isEqualTo("Bước từ tuần trước (đã sửa tên)");

        assertThat(testTask.getSubtasks().get(1)).isSameAs(uncheckedAwarded);
        assertThat(uncheckedAwarded.getCompletionXpAwarded()).isTrue();
        assertThat(uncheckedAwarded.getCompletedAt()).isNull();

        assertThat(testTask.getSubtasks()).noneMatch(step -> removedId.equals(step.getId()));
        assertThat(testTask.getSubtasks().get(2).getTitle()).isEqualTo("Bước mới thêm");
        assertThat(testTask.getSubtasks().get(2).getId()).isNull();
    }

    @Test
    @DisplayName("Bulk Save từ chối ID trùng trong cùng request mà không sửa danh sách hiện có")
    void saveBulkSubtasksRejectsDuplicateIdsWithoutMutatingTask() {
        UUID existingId = UUID.randomUUID();
        Subtask existing = Subtask.builder()
                .id(existingId)
                .task(testTask)
                .title("Bước gốc")
                .estimatedMinutes(5)
                .stepOrder(1)
                .isCompleted(false)
                .build();
        testTask.getSubtasks().add(existing);
        when(ownership.requireForUpdate(taskId)).thenReturn(testTask);

        BulkSubtasksRequest duplicateRequest = new BulkSubtasksRequest(List.of(
                new SubtaskItemRequest(existingId, "Bản 1", 3, Task.EnergyRequirement.LOW, 1, false),
                new SubtaskItemRequest(existingId, "Bản 2", 4, Task.EnergyRequirement.LOW, 2, false)
        ));

        assertThatThrownBy(() -> subtaskService.saveBulkSubtasks(taskId, duplicateRequest))
                .isInstanceOf(InvalidInputException.class);
        assertThat(testTask.getSubtasks()).containsExactly(existing);
        assertThat(existing.getTitle()).isEqualTo("Bước gốc");
        verify(taskRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Bulk Save coi UUID lạ không thuộc task như bước mới thay vì tái sử dụng bản ghi ngoài")
    void saveBulkSubtasksTreatsForeignOrUnknownUuidAsNewSubtask() {
        UUID ownId = UUID.randomUUID();
        Subtask own = Subtask.builder()
                .id(ownId)
                .task(testTask)
                .title("Bước hiện có")
                .estimatedMinutes(3)
                .stepOrder(1)
                .isCompleted(false)
                .build();
        testTask.getSubtasks().add(own);
        UUID foreignId = UUID.randomUUID();
        when(ownership.requireForUpdate(taskId)).thenReturn(testTask);
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BulkSubtasksRequest request = new BulkSubtasksRequest(List.of(
                new SubtaskItemRequest(ownId, "Bước hiện có", 3, Task.EnergyRequirement.LOW, 1, false),
                new SubtaskItemRequest(foreignId, "Bước từ ngoài", 6, Task.EnergyRequirement.MEDIUM, 2, true)
        ));

        subtaskService.saveBulkSubtasks(taskId, request);

        assertThat(testTask.getSubtasks()).hasSize(2);
        Subtask added = testTask.getSubtasks().get(1);
        assertThat(added.getId()).isNull();
        assertThat(added.getTitle()).isEqualTo("Bước từ ngoài");
        assertThat(added.getTask()).isSameAs(testTask);
    }
}
