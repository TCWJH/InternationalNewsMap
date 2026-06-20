import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useAuthStore } from '@/stores/authStore';
import { useAdminPagedNews, useAdminUsers } from '@/hooks/useAdminData';
import { adminApi } from '@/api/admin';
import type { CreateNewsRequest } from '@/types';
import styles from './AdminPage.module.css';

export function AdminPage() {
  const navigate = useNavigate();
  const role = useAuthStore((s) => s.role);
  const [tab, setTab] = useState<'news' | 'users'>('news');
  const [page, setPage] = useState(0);

  if (role !== 'ADMIN') {
    return <div className={styles.denied}>访问拒绝：需要管理员权限</div>;
  }

  const handleBack = () => {
    navigate('/');
  };

  return (
    <div className={styles.page}>
      <div className={styles.pageHeader}>
        <h1 className={styles.title}>管理面板</h1>
        <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-md)' }}>
          <div className={styles.tabs}>
            <button className={`${styles.tab} ${tab === 'news' ? styles.active : ''}`} onClick={() => setTab('news')}>新闻管理</button>
            <button className={`${styles.tab} ${tab === 'users' ? styles.active : ''}`} onClick={() => setTab('users')}>用户管理</button>
          </div>
          <button className={styles.backBtn} onClick={handleBack}>返回</button>
        </div>
      </div>
      <div className={styles.content}>
        {tab === 'news' && <NewsAdminTab page={page} setPage={setPage} />}
        {tab === 'users' && <UsersAdminTab />}
      </div>
    </div>
  );
}

function NewsAdminTab({ page, setPage }: { page: number; setPage: (p: number) => void }) {
  const queryClient = useQueryClient();
  const { data, isLoading } = useAdminPagedNews(page, 20);
  const [showCreate, setShowCreate] = useState(false);
  const [form, setForm] = useState<CreateNewsRequest>({
    countryCode: '', title: '', timeDesc: '', tag: 'TECH', severity: 'STBL', sourceUrl: '',
  });

  const deleteMutation = useMutation({
    mutationFn: (id: number) => adminApi.deleteNews(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin', 'news'] }),
  });

  const createMutation = useMutation({
    mutationFn: (data: CreateNewsRequest) => adminApi.createNews(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['admin', 'news'] });
      setShowCreate(false);
      setForm({ countryCode: '', title: '', timeDesc: '', tag: 'TECH', severity: 'STBL', sourceUrl: '' });
    },
  });

  if (isLoading) return <div className={styles.loading}>加载中...</div>;

  return (
    <div>
      <div style={{ marginBottom: 'var(--space-md)' }}>
        <button className={styles.actionBtn} onClick={() => setShowCreate(!showCreate)}>
          + 创建新闻
        </button>
      </div>

      {showCreate && (
        <div style={{ marginBottom: 'var(--space-md)', padding: 'var(--space-md)', background: 'var(--bg-tertiary)', borderRadius: 'var(--radius-md)' }}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>国家代码</label>
            <input className={styles.formInput} value={form.countryCode} onChange={(e) => setForm({ ...form, countryCode: e.target.value })} />
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>标题</label>
            <input className={styles.formInput} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>时间描述</label>
            <input className={styles.formInput} value={form.timeDesc} onChange={(e) => setForm({ ...form, timeDesc: e.target.value })} />
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>标签</label>
            <select className={styles.formInput} value={form.tag} onChange={(e) => setForm({ ...form, tag: e.target.value })}>
              <option value="TECH">科技</option>
              <option value="ECONOMY">经济</option>
              <option value="ENERGY">能源</option>
            </select>
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>严重程度</label>
            <select className={styles.formInput} value={form.severity} onChange={(e) => setForm({ ...form, severity: e.target.value })}>
              <option value="STBL">稳定</option>
              <option value="WARN">警告</option>
              <option value="CRIT">危急</option>
            </select>
          </div>
          <div style={{ marginTop: 'var(--space-sm)', display: 'flex', gap: 'var(--space-sm)' }}>
            <button className={styles.saveBtn} onClick={() => createMutation.mutate(form)}>保存</button>
            <button className={styles.actionBtn} onClick={() => setShowCreate(false)}>取消</button>
          </div>
        </div>
      )}

      <table className={styles.table}>
        <thead>
          <tr>
            <th>ID</th><th>标题</th><th>国家</th><th>标签</th><th>严重程度</th><th>操作</th>
          </tr>
        </thead>
        <tbody>
          {data?.content?.map((item) => (
            <tr key={item.id}>
              <td>{item.id}</td>
              <td className={styles.truncate}>{item.title}</td>
              <td>{item.countryCode}</td>
              <td>{item.tag === 'TECH' ? '科技' : item.tag === 'ECONOMY' ? '经济' : '能源'}</td>
              <td>{item.severity === 'STBL' ? '稳定' : item.severity === 'WARN' ? '警告' : '危急'}</td>
              <td>
                <button className={styles.actionBtn} onClick={() => {
                  if (confirm('确定删除此新闻？')) deleteMutation.mutate(item.id);
                }}>删除</button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      <div className={styles.pagination}>
        <button disabled={page === 0} onClick={() => setPage(page - 1)}>上一页</button>
        <span>第 {page + 1} 页</span>
        <button disabled={!data || page >= data.totalPages - 1} onClick={() => setPage(page + 1)}>下一页</button>
      </div>
    </div>
  );
}

function UsersAdminTab() {
  const queryClient = useQueryClient();
  const { data: users, isLoading } = useAdminUsers();

  const resetPwdMutation = useMutation({
    mutationFn: ({ id, pwd }: { id: number; pwd: string }) => adminApi.resetPassword(id, pwd),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin', 'users'] }),
  });

  const toggleEnabledMutation = useMutation({
    mutationFn: ({ id, enabled }: { id: number; enabled: boolean }) =>
      adminApi.updateUser(id, { enabled } as any),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin', 'users'] }),
  });

  if (isLoading) return <div className={styles.loading}>加载中...</div>;

  return (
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
              >
                {user.enabled ? '✓' : '✗'}
              </span>
            </td>
            <td>
              <button className={styles.actionBtn} onClick={() => {
                const pwd = prompt('输入新密码:');
                if (pwd) resetPwdMutation.mutate({ id: user.id, pwd });
              }}>重置密码</button>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
