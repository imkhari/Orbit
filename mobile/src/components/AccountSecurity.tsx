import { authenticatedFocusOwner } from '../services/focusOutbox';
import { purgeAccountData } from '../services/purgeAccountData';
import React, { useState } from 'react';
import { isAxiosError } from 'axios';
import { Modal, KeyboardAvoidingView, Platform, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { apiClient } from '../services/api';
import { useAuthStore } from '../store/useAuthStore';
import { ActionButton, ScreenHeader } from '../ui/Controls';
import { useLocale } from '../ui/locale';
import { colors } from '../ui/theme';

type Mode = 'reset' | 'change' | 'delete';

export function AccountSecurity({ mode, onClose }: { mode: Mode; onClose: () => void }) {
  const t = useLocale();
  const [revision] = useState(() => useAuthStore.getState().sessionRevision);
  const user = useAuthStore((state) => state.user);
  const [email, setEmail] = useState(user?.email ?? '');
  const [code, setCode] = useState('');
  const [currentPassword, setCurrentPassword] = useState('');
  const [password, setPassword] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [sent, setSent] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [done, setDone] = useState(false);
  const [resendAt, setResendAt] = useState(0);
  const title = mode === 'reset' ? t('Đặt lại mật khẩu', 'Reset password')
    : mode === 'change' ? t('Đổi mật khẩu', 'Change password') : t('Xóa tài khoản', 'Delete account');
  const emailUnavailable = (error: unknown) => isAxiosError<{ data?: { code?: string } }>(error)
    && error.response?.data?.data?.code === 'EMAIL_DELIVERY_UNAVAILABLE';
  const unavailableMessage = () => t('Chức năng này chưa khả dụng trong bản demo vì chưa bật gửi email.',
    'This feature is unavailable in this demo because email delivery is not enabled.');

  const sendCode = async () => {
    if (busy || (mode !== 'reset' && useAuthStore.getState().sessionRevision !== revision)) return;
    if (Date.now() < resendAt) {
      const seconds = Math.ceil((resendAt - Date.now()) / 1000);
      setMessage(t(`Bạn có thể gửi lại mã sau ${seconds} giây.`, `You can resend the code in ${seconds} seconds.`));
      return;
    }
    if (mode === 'reset' && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      setMessage(t('Nhập địa chỉ email hợp lệ.', 'Enter a valid email address.')); return;
    }
    setBusy(true); setMessage('');
    try {
      await apiClient.post(mode === 'delete' ? '/auth/me/delete-code' : '/auth/forgot-password', { email: email.trim() });
      setSent(true); setResendAt(Date.now() + 60000);
      setMessage(t('Nếu yêu cầu phù hợp, mã sẽ được gửi qua email. Mã có hiệu lực 10 phút. Có thể gửi lại sau 60 giây.',
        'If eligible, a code will arrive by email. It is valid for 10 minutes. You can resend after 60 seconds.'));
    } catch (error) {
      setMessage(emailUnavailable(error) ? unavailableMessage()
        : t('Chưa gửi được yêu cầu. Bạn có thể thử lại sau.', 'Could not send the request. Try again shortly.'));
    }
    finally { setBusy(false); }
  };

  const submit = async () => {
    if (busy || done || (mode !== 'reset' && useAuthStore.getState().sessionRevision !== revision)) return;
    if (mode !== 'delete' && (password.length < 8 || password.length > 72 || password !== confirmation)) {
      setMessage(t('Dùng mật khẩu từ 8–72 ký tự và nhập xác nhận trùng khớp.', 'Use 8–72 characters and match the confirmation.')); return;
    }
    if (mode !== 'change' && !code.trim()) { setMessage(t('Nhập mã trong email.', 'Enter the code from your email.')); return; }
    if (mode === 'change' && !currentPassword) { setMessage(t('Nhập mật khẩu hiện tại.', 'Enter your current password.')); return; }
    setBusy(true); setMessage('');
    const owner = authenticatedFocusOwner();
    let localCleanupFailed = false;
    try {
      if (mode === 'reset') await apiClient.post('/auth/reset-password', { email: email.trim(), code: code.trim(), password });
      if (mode === 'change') await apiClient.post('/auth/change-password', { currentPassword, password });
      if (mode === 'delete') {
        await apiClient.delete('/auth/me', { data: { code: code.trim() } });
        if (owner) {
          try { await purgeAccountData(owner); }
          catch { localCleanupFailed = true; }
        }
      }
      if (mode !== 'reset' && useAuthStore.getState().sessionRevision === revision) {
        useAuthStore.getState().requireSignIn(mode === 'delete'
          ? localCleanupFailed ? 'account-deleted-local-pending' : 'account-deleted'
          : 'password-updated');
      }
      setDone(true); setCode(''); setPassword(''); setCurrentPassword(''); setConfirmation('');
      setMessage(mode === 'delete' ? t('Đã xóa tài khoản và dữ liệu Orbit.', 'Your account and Orbit data have been deleted.')
        : t('Đã lưu mật khẩu mới. Bạn có thể đăng nhập lại.', 'Password updated. You can sign in again.'));
    } catch (error) {
      setMessage(emailUnavailable(error) ? unavailableMessage() : isAxiosError(error) && error.response?.status === 429
        ? t('Bạn đã thử nhiều lần. Hãy nghỉ một chút rồi thử lại.', 'Please wait a little before trying again.')
        : t('Chưa hoàn tất. Kiểm tra thông tin và mã còn hiệu lực rồi thử lại.', 'Could not complete this. Check your details and an unexpired code, then try again.'));
    } finally { setBusy(false); }
  };

  const input = (label: string, value: string, update: (value: string) => void, secure = false) => (
    <View style={styles.field}>
      <Text style={styles.label}>{label}</Text>
      <TextInput accessibilityLabel={label} style={styles.input} value={value} onChangeText={update}
        editable={!busy && !done} secureTextEntry={secure} autoCapitalize="none" autoCorrect={false}
        maxLength={secure ? 72 : 254} keyboardType={label === 'Email' ? 'email-address' : 'default'} />
    </View>
  );
  return <Modal visible animationType="slide" onRequestClose={() => { if (!busy) onClose(); }}>
    <SafeAreaView style={styles.root}>
      <ScreenHeader title={title} onClose={busy ? undefined : onClose} />
      <KeyboardAvoidingView style={styles.root} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
          {mode === 'delete' && !done && <Text style={styles.label}>{t(
            'Việc này sẽ xóa tài khoản, công việc và lịch sử Orbit. Sự kiện trên Google được giữ lại. Nhập mã gửi tới email của bạn để xác nhận.',
            'This deletes your account, tasks and Orbit history. Google events are kept. Confirm with the code sent to your email.')}</Text>}
          {!done && <>
            {mode === 'reset' && input('Email', email, setEmail)}
            {mode !== 'change' && <ActionButton variant="secondary" disabled={busy}
              label={busy ? t('Đang xử lý…', 'Working…') : sent ? t('Gửi lại mã', 'Resend code') : t('Gửi mã xác nhận', 'Send verification code')}
              onPress={() => void sendCode()} />}
            {(sent || mode === 'change') && <>
              {mode !== 'change' && input(t('Mã xác nhận trong email', 'Email verification code'), code, setCode)}
              {mode === 'change' && input(t('Mật khẩu hiện tại', 'Current password'), currentPassword, setCurrentPassword, true)}
              {mode !== 'delete' && <>
                {input(t('Mật khẩu mới', 'New password'), password, setPassword, true)}
                {input(t('Nhập lại mật khẩu mới', 'Confirm new password'), confirmation, setConfirmation, true)}
              </>}
              <ActionButton label={busy ? t('Đang xử lý…', 'Working…') : title} disabled={busy} onPress={() => void submit()} />
            </>}
          </>}
          {!!message && <Text style={styles.notice} accessibilityLiveRegion="polite">{message}</Text>}
          <ActionButton variant="quiet" disabled={busy} label={done ? t('Quay lại đăng nhập', 'Back to sign in') : t('Đóng', 'Close')} onPress={onClose} />
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  </Modal>;
}

export function AccountSecurityActions() {
  const t = useLocale();
  const [mode, setMode] = useState<Mode | null>(null);
  const passwordEnabled = useAuthStore((state) => state.user?.passwordEnabled !== false);
  return <View style={styles.field}>
    {passwordEnabled && <ActionButton variant="secondary" label={t('Đổi mật khẩu', 'Change password')} onPress={() => setMode('change')} />}
    <ActionButton variant="quiet" label={t('Xóa tài khoản', 'Delete account')} onPress={() => setMode('delete')} />
    {mode && <AccountSecurity mode={mode} onClose={() => setMode(null)} />}
  </View>;
}

const styles = StyleSheet.create({
  root: { flex: 1, backgroundColor: colors.canvas },
  content: { padding: 24, gap: 16, paddingBottom: 48 },
  field: { gap: 8 },
  label: { color: colors.text, fontSize: 16, lineHeight: 24 },
  input: { minHeight: 48, minWidth: 44, padding: 12, color: colors.text, backgroundColor: colors.surface,
    borderColor: colors.outline, borderWidth: 1, borderRadius: 12, fontSize: 16 },
  notice: { color: colors.text, fontSize: 16, lineHeight: 24 },
});
