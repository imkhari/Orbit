import AsyncStorage from '@react-native-async-storage/async-storage';
import { isAxiosError } from 'axios';
import { apiClient, TaskService } from '../api';
import type { AIDecomposeResponse, ApiResponse, RefinedStep, StepDifficulty, StepRefinementCommand, Task, TaskResponse } from '../../types';
import { mutationKey } from './taskMutations';

const storageKey = (owner: string) => `orbit-step-refinement:${owner}`;
let writes: Promise<unknown> = Promise.resolve();
const serial = <T>(operation: () => Promise<T>): Promise<T> => {
  const next = writes.catch(() => undefined).then(operation);
  writes = next;
  return next;
};
export const removeRefinementOwner = (owner: string) => serial(() => AsyncStorage.removeItem(storageKey(owner)));

export function validRefinedSteps(steps: RefinedStep[]) {
  return steps.length >= 2 && steps.length <= 3 && steps.every((step, index) =>
    !!step.title.trim() && step.title.trim().length <= 255 && Number.isInteger(step.estimatedMinutes)
    && step.estimatedMinutes >= 1 && step.estimatedMinutes <= (index === 0 ? 4 : 20)
    && ['LOW', 'MEDIUM', 'HIGH'].includes(step.energyLevel));
}

export class RefinementClosed extends Error {}
export class RefinementPendingElsewhere extends Error {}

/** A durable command is retried exactly; no background replay or offline checklist replacement. */
export class StepRefinementSession {
  command: StepRefinementCommand | null = null;
  recovered: { task: Task; firstSubtaskId: string; oldStepId: string } | null = null;
  private active = true;
  private generation = 0;
  private operation: AbortController | null = null;
  constructor(readonly owner: string, readonly revision: number, readonly taskId: string,
    readonly stepId: string, readonly expectedVersion: number, private current: () => boolean) {}
  isCurrent() { return this.active && this.current(); }
  activate() { this.active = true; }
  private check(generation = this.generation) { if (generation !== this.generation || !this.isCurrent()) throw new RefinementClosed(); }
  close() { this.active = false; this.generation++; this.operation?.abort(); }
  async restore() {
    const generation = this.generation;
    const value = await serial(() => AsyncStorage.getItem(storageKey(this.owner)));
    this.check(generation);
    if (value) {
      const command: StepRefinementCommand = JSON.parse(value);
      const sameTarget = command.taskId === this.taskId && command.stepId === this.stepId;
      if (sameTarget) this.command = command;
      try {
        const config = { orbitRevision: this.revision, timeout: 10000 };
        const checked = await apiClient.post<ApiResponse<{ firstSubtaskId: string } | null>>(
          `/tasks/${command.taskId}/subtasks/${command.stepId}/refinement/check`,
          { key: command.key, expectedVersion: command.expectedVersion, steps: command.steps }, config);
        this.check(generation);
        const latest = await TaskService.getTask(command.taskId);
        this.check(generation);
        if (checked.data.data) {
          this.recovered = { task: latest, firstSubtaskId: checked.data.data.firstSubtaskId, oldStepId: command.stepId };
          await this.clear(command.key); this.check(generation); this.command = null; return null;
        }
        const target = latest.subtasks.find((step) => step.id === command.stepId && !step.isCompleted);
        if (!target || latest.status === 'DONE' || latest.syncVersion !== command.expectedVersion) {
          if (sameTarget) return this.command; // Let the explicit retry surface a conflict without losing the draft.
          await this.clear(command.key); this.check(generation); return null;
        }
      } catch (error) {
        this.check(generation);
        if (isAxiosError(error) && error.response?.status === 404) {
          await this.clear(command.key); this.command = null; this.check(generation); return null;
        }
        throw error;
      }
      if (!sameTarget) throw new RefinementPendingElsewhere();
      this.command = command;
    }
    return this.command;
  }
  async preview(reason: StepDifficulty, context: string, language: 'vi' | 'en') {
    const generation = this.generation;
    this.check(generation);
    if (this.command) throw new Error('Resolve the existing command first');
    const controller = new AbortController(); this.operation = controller;
    const config = { timeout: 6000, signal: controller.signal, orbitRevision: this.revision };
    const response = await apiClient.post<ApiResponse<AIDecomposeResponse>>(
      `/tasks/${this.taskId}/subtasks/${this.stepId}/refinement/preview`,
      { expectedVersion: this.expectedVersion, reason, context, language },
      config);
    this.check(generation);
    return response.data.data;
  }
  async apply(steps: RefinedStep[]) {
    const generation = this.generation;
    this.check(generation);
    if (!this.command) {
      if (!validRefinedSteps(steps)) throw new Error('Invalid refined steps');
      const command: StepRefinementCommand = { key: mutationKey(), taskId: this.taskId, stepId: this.stepId,
        expectedVersion: this.expectedVersion, steps: steps.map((step) => ({ ...step, title: step.title.trim() })) };
      await serial(async () => {
        this.check(generation);
        const pending = await AsyncStorage.getItem(storageKey(this.owner));
        if (pending) throw new RefinementPendingElsewhere();
        await AsyncStorage.setItem(storageKey(this.owner), JSON.stringify(command));
      });
      this.command = command;
    }
    this.check(generation);
    const command = this.command;
    try {
      const config = { orbitRevision: this.revision, timeout: 10000 };
      const response = await apiClient.post<ApiResponse<{ task: TaskResponse; firstSubtaskId: string }>>(
        `/tasks/${this.taskId}/subtasks/${this.stepId}/refinement/apply`,
        { key: command.key, expectedVersion: command.expectedVersion, steps: command.steps },
        config);
      this.check(generation);
      // A receipt may predate later edits. Fetch current state before updating the cache.
      const task: Task = await TaskService.getTask(this.taskId);
      this.check(generation);
      await this.clear(command.key);
      this.check(generation);
      this.command = null;
      return { task, firstSubtaskId: response.data.data.firstSubtaskId };
    } catch (error) {
      this.check(generation);
      if (isAxiosError(error) && [400, 404, 409].includes(error.response?.status ?? 0)) {
        await this.clear(command.key);
        this.command = null;
      }
      throw error;
    }
  }
  private clear(key: string) {
    return serial(async () => {
      const value = await AsyncStorage.getItem(storageKey(this.owner));
      if (value && (JSON.parse(value) as StepRefinementCommand).key === key)
        await AsyncStorage.removeItem(storageKey(this.owner));
    });
  }
}
