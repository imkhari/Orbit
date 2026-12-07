export type EnergyLevel = 'LOW' | 'MEDIUM' | 'HIGH';
export type TaskStatus = 'BACKLOG' | 'TODO' | 'DOING' | 'DONE';
export type UrgencyLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export interface UserProfile {
  passwordEnabled?: boolean;
  id: string;
  email: string;
  displayName: string;
  avatarUrl?: string;
  currentEnergyLevel: EnergyLevel;
}

export interface Subtask {
  id: string;
  taskId: string;
  title: string;
  estimatedMinutes: number;
  energyLevel: EnergyLevel;
  stepOrder: number;
  isCompleted: boolean;
  completedAt?: string;
}

export interface Task {
  syncVersion?: number;
  id: string;
  clientId?: string;
  captureKey?: string;
  captureAttempted?: boolean;
  captureRejected?: boolean;
  boardId: string;
  title: string;
  description?: string;
  resumeNote?: string | null;
  status: TaskStatus;
  urgency: UrgencyLevel;
  energyRequired: EnergyLevel;
  deadline?: string | null;
  estimatedMinutes?: number;
  position: number;
  subtasks: Subtask[];
  priorityScore?: number;
  isOverdue?: boolean;
  isDimmed?: boolean;
  createdAt: string;
  completedAt?: string;
}

export interface KanbanColumn {
  id: string;
  type: TaskStatus;
  title: string;
  wipLimit?: number;
  tasks: Task[];
}

export interface Board {
  id: string;
  title: string;
  icon: string;
  columns: KanbanColumn[];
}

export interface SuggestedSubtask {
  stepOrder: number;
  title: string;
  estimatedMinutes: number;
  energyLevel: EnergyLevel;
  isRecommendedStarter?: boolean;
}

export interface AIDecomposeResponse {
  taskId: string;
  estimatedTotalMinutes?: number;
  isFallback?: boolean;
  reasoningSummary?: string;
  suggestedSubtasks: SuggestedSubtask[];
}

export interface SubtaskResponse {
  id: string;
  taskId: string;
  title: string;
  estimatedMinutes: number;
  energyLevel: EnergyLevel;
  stepOrder: number;
  isCompleted: boolean;
  completedAt?: string;
}

export interface BulkSubtasksRequest {
  subtasks: Array<{
    title: string;
    estimatedMinutes?: number;
    energyLevel?: EnergyLevel;
    stepOrder?: number;
    isCompleted?: boolean;
  }>;
}

export interface StreakResponse {
  userId?: string;
  currentStreak: number;
  longestStreak: number;
  freezeCredits: number;
  streakState: 'ACTIVE' | 'FROZEN' | 'RESET';
  totalXp: number;
  currentLevel: number;
  isFrozenToday?: boolean;
  lastActiveDate?: string;
  gentleMessage?: string;
}

export interface FocusSessionResponse {
  id: string;
  taskId?: string;
  taskTitle?: string;
  durationMinutes: number;
  isCompleted: boolean;
  earnedXp: number;
  completedAt?: string;
  createdAt?: string;
}

export interface LogFocusSessionRequest {
  taskId: string;
  durationMinutes: number;
  isCompleted?: boolean;
}

export interface UpdateTaskRequest {
  title?: string;
  description?: string;
  resumeNote?: string;
  energyRequired?: EnergyLevel;
  urgency?: UrgencyLevel;
  estimatedMinutes?: number;
  deadline?: string;
  clearDeadline?: boolean;
}

export interface TaskResponse {
  syncVersion?: number;
  id: string;
  captureKey?: string;
  userId?: string;
  boardId?: string;
  title: string;
  description?: string;
  resumeNote?: string | null;
  status: TaskStatus;
  urgency: UrgencyLevel;
  energyRequired: EnergyLevel;
  estimatedMinutes?: number;
  position?: number;
  subtaskCount: number;
  completedSubtaskCount: number;
  deadline?: string;
  createdAt: string;
  completedAt?: string;
  priorityScore?: number;
  isOverdue?: boolean;
  isDimmed?: boolean;
  subtasks?: SubtaskResponse[];
}

export interface RescueTaskRequest {
  boardId?: string;
  currentEnergy?: EnergyLevel;
  availableMinutes?: number;
}

export interface RescueTaskResponse {
  task: TaskResponse;
  starterSubtask?: SubtaskResponse;
  gentleEncouragement: string;
  whyRecommended: string;
  priorityScore: number;
}

export interface BoardResponse {
  id: string;
  userId?: string;
  title: string;
  icon: string;
  colorTheme?: string;
  isArchived: boolean;
  position: number;
  totalTasks: number;
  doingTasks: number;
  todoTasks: number;
  createdAt?: string;
  updatedAt?: string;
}

export interface CreateBoardRequest {
  title: string;
  icon?: string;
  colorTheme?: string;
}

export interface UpdateBoardRequest {
  title?: string;
  icon?: string;
  colorTheme?: string;
  position?: number;
  isArchived?: boolean;
}

export interface ApiResponse<T> {
  success: boolean;
  data: T;
  message?: string;
  timestamp?: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserProfile;
}

export interface RegisterRequest {
  email: string;
  password: string;
  displayName: string;
  initialEnergyLevel?: EnergyLevel;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface UpdateProfileRequest {
  displayName?: string;
  energyLevel?: EnergyLevel;
}

export type SoundscapeType = 'NONE' | 'BROWN_NOISE' | 'RAIN' | 'FOREST' | 'WAVES';

export interface UserSettings {
  defaultEnergyLevel: EnergyLevel;
  pomodoroMinutes: 15 | 25 | 45;
  soundscape: SoundscapeType;
  hapticFeedbackEnabled: boolean;
  gentleNotificationsEnabled: boolean;
  hideRedAlerts: boolean;
}

export type StepDifficulty = 'TOO_BIG' | 'UNCLEAR' | 'MISSING_RESOURCE';
export interface RefinedStep {
  title: string;
  estimatedMinutes: number;
  energyLevel: EnergyLevel;
}
export interface StepRefinementCommand {
  key: string;
  taskId: string;
  stepId: string;
  expectedVersion: number;
  steps: RefinedStep[];
}

export interface WeeklyStepsResponse {
  weekStart: string;
  weekEnd: string;
  timeZone: string;
  completedSteps: number;
}
