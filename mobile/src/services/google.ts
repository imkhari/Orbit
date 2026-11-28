import { Linking } from 'react-native';
import { isAxiosError } from 'axios';
import { apiClient } from './api';
import type { ApiResponse, AuthResponse } from '../types';

type Purpose = 'sign-in' | 'link' | 'calendar';
type Start = { authorizationUrl: string; ticket: string };
type Result = { pending: boolean; auth?: AuthResponse };
export type CalendarStatus = {
  available: boolean;
  connected: boolean;
  requiresReconnect: boolean;
  lastSyncedAt?: string;
};

export async function authorizeGoogle(purpose: Purpose, signal: AbortSignal): Promise<AuthResponse | undefined> {
  const start = await apiClient.post<ApiResponse<Start>>(`/google/${purpose}/start`, undefined, { signal });
  const { authorizationUrl, ticket } = start.data.data;
  if (!authorizationUrl.startsWith('https://accounts.google.com/')) throw new Error('Invalid Google authorization URL');
  await Linking.openURL(authorizationUrl);
  const expiry = Date.now() + 300_000;
  const path = purpose === 'sign-in' ? '/google/sign-in/finish' : '/google/account/finish';
  while (!signal.aborted && Date.now() < expiry) {
    const result = await apiClient.post<ApiResponse<Result>>(path, { ticket }, { signal, timeout: 15000 });
    if (!result.data.data.pending) return result.data.data.auth;
    await new Promise((resolve) => setTimeout(resolve, 1500));
  }
  throw new Error('Google request expired');
}

export const googleCalendar = {
  async status() {
    return (await apiClient.get<ApiResponse<CalendarStatus>>('/google/calendar')).data.data;
  },
  async sync() {
    return (await apiClient.post<ApiResponse<CalendarStatus>>('/google/calendar/sync', undefined, { timeout: 30000 })).data.data;
  },
  async disconnect() {
    return (await apiClient.delete<ApiResponse<CalendarStatus>>('/google/calendar')).data.data;
  },
};

const errors: Record<string, string> = {
  'Google integration is not configured.': 'Orbit chưa được cấu hình kết nối Google.',
  'Email already in Orbit. Sign in with your password and link Google in Settings.':
    'Email này đã có tài khoản. Đăng nhập bằng mật khẩu rồi liên kết Google trong Cài đặt.',
  'Choose the Google account that matches your Orbit email.': 'Hãy chọn tài khoản Google có cùng email với Orbit.',
  'Google authorization was cancelled or could not be completed.': 'Chưa hoàn tất cấp quyền Google. Bạn có thể thử lại.',
  'Google Calendar could not connect. Try again shortly.': 'Chưa kết nối được Google Calendar. Bạn có thể thử lại.',
  'Google Calendar could not sync. Try again shortly.': 'Chưa đồng bộ được Google Calendar. Bạn có thể thử lại.',
};

export function googleError(error: unknown, t: (vi: string, en: string) => string) {
  const message = isAxiosError<{ message?: string }>(error) ? error.response?.data?.message : undefined;
  if (message && errors[message]) return t(errors[message], message);
  return t('Chưa kết nối được với Google. Bạn có thể thử lại.', 'Could not connect to Google. Try again.');
}
