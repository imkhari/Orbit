export interface CompletedFocus {
  taskId: string;
  durationMinutes: number;
  isCompleted: true;
  clientSessionKey: string;
  startedAt: string;
  completedAt: string;
  timezone: string;
}
export interface PendingFocus {
  owner: string;
  payload: CompletedFocus;
  attempts: number;
  nextAttemptAt: number;
  blocked: boolean;
}
export interface OutboxDependencies {
  read: () => Promise<string | null>;
  write: (value: string) => Promise<void>;
  send: (entry: PendingFocus) => Promise<void>;
  currentOwner: () => string | null;
  retryable: (error: unknown) => boolean;
  changed: (entries: PendingFocus[]) => void;
  now?: () => number;
}

/** Persist first. Every network send is fenced by the currently authenticated account. */
export class FocusOutbox {
  private entries: PendingFocus[] = [];
  private writes: Promise<unknown> = Promise.resolve();
  private hydration?: Promise<void>;
  private flushing?: Promise<void>;
  private now: () => number;
  constructor(private dependencies: OutboxDependencies) { this.now = dependencies.now ?? Date.now; }
  hydrate(): Promise<void> {
    if (!this.hydration) this.hydration = this.dependencies.read().then((raw) => {
      const parsed: unknown = raw ? JSON.parse(raw) : [];
      if (!Array.isArray(parsed)) throw new Error('Invalid focus outbox');
      // Retain entries intact. Malformed storage must never silently erase completed work.
      this.entries = parsed as PendingFocus[];
      this.dependencies.changed([...this.entries]);
    }).catch((error: unknown) => { this.hydration = undefined; throw error; });
    return this.hydration;
  }
  private async mutate(update: (current: PendingFocus[]) => PendingFocus[]) {
    await this.hydrate();
    const operation = this.writes.then(async () => {
      const next = update(this.entries);
      await this.dependencies.write(JSON.stringify(next));
      this.entries = next;
      this.dependencies.changed([...next]);
    });
    this.writes = operation.catch(() => undefined);
    return operation;
  }
  async enqueue(owner: string, payload: CompletedFocus) {
    await this.mutate((items) => items.some((item) => item.owner === owner && item.payload.clientSessionKey === payload.clientSessionKey)
      ? items : [...items, { owner, payload, attempts: 0, nextAttemptAt: 0, blocked: false }]);
  }
  async removeOwner(owner: string) {
    await this.mutate((items) => items.filter((item) => item.owner !== owner));
  }
  async retry(owner: string) {
    await this.mutate((items) => items.map((item) => item.owner === owner ? { ...item, nextAttemptAt: 0, blocked: false } : item));
    await this.flush();
  }
  flush(): Promise<void> {
    if (this.flushing) return this.flushing;
    this.flushing = this.run().finally(() => { this.flushing = undefined; });
    return this.flushing;
  }
  private async run() {
    await this.hydrate();
    const owner = this.dependencies.currentOwner();
    if (!owner) return;
    for (const entry of [...this.entries]) {
      if (this.dependencies.currentOwner() !== owner) return;
      if (entry.owner !== owner || entry.blocked || entry.nextAttemptAt > this.now()) continue;
      try {
        await this.dependencies.send(entry);
      } catch (error) {
        const attempts = entry.attempts + 1;
        const blocked = !this.dependencies.retryable(error);
        await this.mutate((items) => items.map((item) => item === entry ? { ...item, attempts, blocked,
          nextAttemptAt: this.now() + Math.min(300000, 2000 * 2 ** Math.min(attempts, 8)) } : item));
        continue;
      }
      // If acknowledgement persistence fails, keep it and replay the same key later.
      await this.mutate((items) => items.filter((item) => item !== entry));
    }
  }
}
