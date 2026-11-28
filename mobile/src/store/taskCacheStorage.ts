import AsyncStorage from '@react-native-async-storage/async-storage';
import { StateStorage } from 'zustand/middleware';

let writes: Promise<unknown> = Promise.resolve();

function write(operation: () => Promise<unknown>) {
  writes = writes.catch(() => undefined).then(operation);
  return writes.catch(() => undefined);
}

export const taskCacheStorage: StateStorage = {
  getItem: (key) => AsyncStorage.getItem(key),
  setItem: (key, value) => write(() => AsyncStorage.setItem(key, value)),
  removeItem: (key) => write(() => AsyncStorage.removeItem(key)),
};

export const waitForTaskCache = () => writes;
