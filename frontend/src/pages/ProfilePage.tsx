import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { authApi } from '@/api/client';
import { uploadApi } from '@/api/upload';
import styles from './admin/AdminPage.module.css';

export function ProfilePage() {
  const navigate = useNavigate();
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const username = useAuthStore((s) => s.username);
  const profile = useAuthStore((s) => s.profile);
  const fetchProfile = useAuthStore((s) => s.fetchProfile);
  const updateProfile = useAuthStore((s) => s.updateProfile);

  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [address, setAddress] = useState('');
  const [oldPassword, setOldPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [pwdError, setPwdError] = useState('');
  const [pwdSuccess, setPwdSuccess] = useState(false);
  const [avatarError, setAvatarError] = useState('');
  const [avatarSuccess, setAvatarSuccess] = useState(false);

  useEffect(() => {
    if (isAuthenticated) fetchProfile();
  }, [isAuthenticated, fetchProfile]);

  // profile 数据变化时同步表单（渲染期调整模式，避免 effect 内同步 setState）
  const [syncedProfile, setSyncedProfile] = useState(profile);
  if (profile !== syncedProfile) {
    setSyncedProfile(profile);
    setEmail(profile?.email || '');
    setPhone(profile?.phone || '');
    setAddress(profile?.address || '');
  }

  if (!isAuthenticated) {
    return <div className={styles.denied}>请先登录</div>;
  }

  const handleSaveProfile = async () => {
    await updateProfile({ email, phone, address });
  };

  const handleChangePassword = async () => {
    setPwdError('');
    setPwdSuccess(false);
    if (!oldPassword || !newPassword) {
      setPwdError('请填写当前密码和新密码');
      return;
    }
    if (newPassword !== confirmPassword) {
      setPwdError('两次输入的新密码不一致');
      return;
    }
    try {
      const res = await authApi.changePassword({
        oldPassword,
        newPassword,
        confirmPassword,
      });
      if (res.data.success) {
        setOldPassword('');
        setNewPassword('');
        setConfirmPassword('');
        setPwdSuccess(true);
      } else {
        setPwdError(res.data.message || '修改密码失败');
      }
    } catch {
      setPwdError('修改密码失败');
    }
  };

  const handleAvatarUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setAvatarError('');
    setAvatarSuccess(false);
    try {
      const res = await uploadApi.uploadAvatar(file);
      if (res.data.success) {
        setAvatarSuccess(true);
        fetchProfile();
      } else {
        setAvatarError(res.data.message || '头像上传失败');
      }
    } catch (err: unknown) {
      const error = err as { response?: { data?: { message?: string } } };
      setAvatarError(error.response?.data?.message || '头像上传失败');
    }
  };

  const handleBack = () => {
    navigate('/');
  };

  return (
    <div className={styles.page}>
      <div className={styles.pageHeader}>
        <h1 className={styles.title}>个人资料</h1>
        <button className={styles.backBtn} onClick={handleBack}>
          返回
        </button>
      </div>

      <div className={styles.content}>
        <div className={styles.profileGrid}>
          <div className={styles.avatarSection}>
            <div className={styles.avatarLarge}>
              {profile?.avatarUrl ? (
                <img
                  src={profile.avatarUrl}
                  alt="avatar"
                  style={{ width: '100%', height: '100%', borderRadius: '50%' }}
                />
              ) : (
                '👤'
              )}
            </div>
            <label
              style={{
                cursor: 'pointer',
                color: 'var(--accent-primary)',
                fontSize: 'var(--text-sm)',
              }}
            >
              上传头像
              <input
                type="file"
                accept="image/*"
                onChange={handleAvatarUpload}
                style={{ display: 'none' }}
              />
            </label>
            {avatarError && (
              <div style={{ color: 'var(--color-danger)', fontSize: 'var(--text-xs)', marginTop: '4px' }}>
                {avatarError}
              </div>
            )}
            {avatarSuccess && (
              <div style={{ color: 'var(--color-success)', fontSize: 'var(--text-xs)', marginTop: '4px' }}>
                头像上传成功
              </div>
            )}
          </div>

          <div className={styles.formSection}>
            <div className={styles.sectionTitle}>个人信息</div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel}>用户名</label>
              <input
                className={styles.formInput}
                value={username || ''}
                disabled
              />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel}>邮箱</label>
              <input
                className={styles.formInput}
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel}>电话</label>
              <input
                className={styles.formInput}
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
              />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel}>地址</label>
              <input
                className={styles.formInput}
                value={address}
                onChange={(e) => setAddress(e.target.value)}
              />
            </div>
            <button className={styles.saveBtn} onClick={handleSaveProfile}>
              保存
            </button>

            <div className={styles.divider} />

            <div className={styles.sectionTitle}>修改密码</div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel}>当前密码</label>
              <input
                className={styles.formInput}
                type="password"
                value={oldPassword}
                onChange={(e) => setOldPassword(e.target.value)}
              />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel}>新密码</label>
              <input
                className={styles.formInput}
                type="password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
              />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel}>确认新密码</label>
              <input
                className={styles.formInput}
                type="password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
              />
            </div>
            {pwdError && (
              <div
                style={{
                  color: 'var(--color-danger)',
                  fontSize: 'var(--text-xs)',
                  marginBottom: '8px',
                }}
              >
                {pwdError}
              </div>
            )}
            {pwdSuccess && (
              <div
                style={{
                  color: 'var(--color-success)',
                  fontSize: 'var(--text-xs)',
                  marginBottom: '8px',
                }}
              >
                密码修改成功
              </div>
            )}
            <button
              className={styles.saveBtn}
              onClick={handleChangePassword}
            >
              修改密码
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
