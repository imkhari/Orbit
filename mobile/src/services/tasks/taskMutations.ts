import type { Task, TaskStatus, UpdateTaskRequest } from '../../types';

export type TaskMutationPayload =
  | { kind: 'UPDATE'; update: UpdateTaskRequest }
  | { kind: 'STATUS'; status: TaskStatus }
  | { kind: 'SUBTASK'; subtaskId: string; completed: boolean };
export type TaskMutation = TaskMutationPayload & {
  key: string;
  taskId: string;
  expectedVersion: number;
  createdAt: string;
  attempted?: boolean;
  blocked?: 'CONFLICT' | 'WIP' | 'INVALID';
};
export const mutationKey = () => `mutation-${Date.now()}-${Math.random().toString(36).slice(2)}`;

/** Reapply local intent after reads/acks. Never render two DOING tasks, including remote conflicts. */
export function overlayTaskMutations(tasks: Task[], operations: TaskMutation[]): Task[] {
  let result = tasks;
  for (const operation of operations) {
    if (operation.kind === 'STATUS' && operation.blocked) continue;
    if (operation.kind === 'STATUS' && operation.status === 'DOING'
        && result.some((task) => task.id !== operation.taskId && task.clientId !== operation.taskId && task.status === 'DOING')) continue;
    result = result.map((task) => {
      if (task.id !== operation.taskId && task.clientId !== operation.taskId) return task;
      switch (operation.kind) {
        case 'UPDATE': {
          const { clearDeadline, ...update } = operation.update;
          return { ...task, ...update, ...(clearDeadline ? { deadline: null } : {}) };
        }
        case 'STATUS': return { ...task, status: operation.status,
          completedAt: operation.status === 'DONE' ? operation.createdAt : undefined };
        case 'SUBTASK': return { ...task, subtasks: task.subtasks.map((step) => step.id === operation.subtaskId
          ? { ...step, isCompleted: operation.completed, completedAt: operation.completed ? operation.createdAt : undefined } : step) };
      }
    });
  }
  return result;
}

export const mutationBody = (operation: TaskMutation) => {
  const { taskId: _taskId, createdAt: _createdAt, attempted: _attempted, blocked: _blocked, ...body } = operation;
  return body;
};

export function hasSendableMutations(operations: TaskMutation[]): boolean {
  const blocked = new Set<string>();
  for (const operation of operations) {
    if (operation.blocked) blocked.add(operation.taskId);
    if (!blocked.has(operation.taskId) && !operation.taskId.startsWith('temp-')) return true;
  }
  return false;
}
