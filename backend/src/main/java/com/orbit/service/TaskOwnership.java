package com.orbit.service;

import com.orbit.entity.Task;
import com.orbit.entity.User;
import com.orbit.exception.ResourceNotFoundException;
import com.orbit.repository.TaskRepository;
import com.orbit.security.CurrentAccount;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TaskOwnership {
    private final TaskRepository tasks;
    private final com.orbit.repository.UserRepository users;

    public User account() {
        return CurrentAccount.require();
    }

    public Task requireForUpdate(UUID taskId) {
        UUID owner = account().getId();
        users.lockById(owner).orElseThrow(() -> new ResourceNotFoundException("Tài khoản", owner));
        return tasks.lockOwned(taskId, owner)
                .orElseThrow(() -> new ResourceNotFoundException("Việc", taskId));
    }

    public Task require(UUID taskId) {
        return tasks.findByIdAndUserId(taskId, account().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Việc", taskId));
    }
}
