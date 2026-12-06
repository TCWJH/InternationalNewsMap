import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useAdminUsers, useUserStats } from '@/hooks/useAdminData';
import { adminApi } from '@/api/admin';
import type { AdminUserDTO } from '@/types';
import styles from './AdminPage.module.css';

export function UsersAdminTab() {
  const queryClient = useQueryClient();
  const { data: users, isLoading } = useAdminUsers();
  const { data: stats } = useUserStats();
  const [editingUser, setEditingUser] = useState<AdminUserDTO | null>(null);

  const resetPwdMutation = useMutation({
    mutationFn: ({ id, pwd }: { id: number; pwd: string }) => adminApi.resetPassword(id, pwd),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin', 'users'] }),
  });

  const toggleEnabledMutation = useMutation({
    mutationFn: ({ id, enabled }: { id: number; enabled: boolean }) =>
      adminApi.updateUser(id, { enabled } as Partial<AdminUserDTO>),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin', 'users'] }),
  });

  const updateUserMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: Partial<AdminUserDTO> }) =>
      adminApi.updateUser(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['admin', 'users'] });
      setEditingUser(null);
    },
  });

  if (isLoading) return <div className={styles.loading}>加载中...</div>;

  return (
    <div>
      {stats && (
        <div style={{ display: 'flex', gap: 'var(--space-md)', marginBottom: 'var(--space-md)' }}>
          <StatCard label="总用户" value={stats.totalUsers} />
          <StatCard label="已启用" value={stats.activeUsers} />
          <StatCard label="在线" value={stats.onlineUsers} highlight />
        </div>
      )}

      <table className={styles.table}>
        <thead>
          <tr>
            <th>ID</th><th>用户名</th><th>角色</th><th>邮箱</th><th>启用状态</th><th>操作</th>
          </tr>
        </thead>
        <tbody>
          {users?.map((user) => (
            <tr key={user.id}>
              <td>{user.id}</td>
              <td>{user.username}</td>
              <td>{user.role === 'ADMIN' ? '管理员' : '用户'}</td>
              <td>{user.email || '-'}</td>
              <td>
                <span
                  style={{ cursor: 'pointer', color: user.enabled ? 'var(--color-success)' : 'var(--color-danger)' }}
                  onClick={() => toggleEnabledMutation.mutate({ id: user.id, enabled: !user.enabled })}
                  title={user.enabled ? '点击禁用' : '点击启用'}
                >
                  {user.enabled ? '✓ 启用' : '✗ 禁用'}
                </span>
              </td>
              <td style={{ display: 'flex', gap: 6 }}>
                <button className={styles.actionBtn} onClick={() => setEditingUser(user)}>编辑</button>
                <button className={styles.actionBtn} onClick={() => {
                  const pwd = prompt('输入新密码（至少 6 位）：');
                  if (pwd && pwd.length >= 6) {
                    resetPwdMutation.mutate({ id: user.id, pwd });
                  } else if (pwd) {
                    alert('密码长度至少 6 位');
                  }
                }}>重置密码</button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      {editingUser && (
        <UserEditDialog
          user={editingUser}
          onClose={() => setEditingUser(null)}
          onSave={(data) => updateUserMutation.mutate({ id: editingUser.id, data })}
          saving={updateUserMutation.isPending}
        />
      )}
    </div>
  );
}

function StatCard({ label, value, highlight }: { label: string; value: number; highlight?: boolean }) {
  return (
    <div
      style={{
        flex: 1,
        padding: 'var(--space-md)',
        background: highlight ? 'var(--bg-tertiary)' : 'var(--bg-secondary)',
        border: highlight ? '1px solid var(--accent-primary)' : '1px solid var(--border-primary)',
        borderRadius: 'var(--radius-md)',
        textAlign: 'center',
      }}
    >
      <div style={{ color: 'var(--text-secondary)', fontSize: 'var(--text-sm)' }}>{label}</div>
      <div style={{ fontSize: 'var(--text-2xl)', fontWeight: 700, color: highlight ? 'var(--accent-primary)' : 'var(--text-primary)' }}>
        {value}
      </div>
    </div>
  );
}

function UserEditDialog({
  user,
  onClose,
  onSave,
  saving,
}: {
  user: AdminUserDTO;
  onClose: () => void;
  onSave: (data: Partial<AdminUserDTO>) => void;
  saving: boolean;
}) {
  const [email, setEmail] = useState(user.email || '');
  const [phone, setPhone] = useState(user.phone || '');
  const [address, setAddress] = useState(user.address || '');

  return (
    <div className={styles.dialogOverlay} onClick={onClose}>
      <div className={styles.dialog} onClick={(e) => e.stopPropagation()}>
        <div className={styles.dialogHeader}>
          <span>编辑用户 #{user.id} - {user.username}</span>
          <span style={{ cursor: 'pointer' }} onClick={onClose}>✕</span>
        </div>
        <div className={styles.dialogBody}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>邮箱</label>
            <input className={styles.formInput} value={email} onChange={(e) => setEmail(e.target.value)} />
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>手机</label>
            <input className={styles.formInput} value={phone} onChange={(e) => setPhone(e.target.value)} />
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>地址</label>
            <input className={styles.formInput} value={address} onChange={(e) => setAddress(e.target.value)} />
          </div>
        </div>
        <div className={styles.dialogFooter}>
          <button className={styles.saveBtn} disabled={saving} onClick={() => onSave({ email, phone, address })}>
            {saving ? '保存中...' : '保存'}
          </button>
          <button className={styles.actionBtn} onClick={onClose}>取消</button>
        </div>
      </div>
    </div>
  );
}
