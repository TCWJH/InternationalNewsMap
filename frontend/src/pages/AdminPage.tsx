import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useAuthStore } from '@/stores/authStore';
import { useAdminPagedNews, useAdminUsers, useUserStats } from '@/hooks/useAdminData';
import { adminApi } from '@/api/admin';
import type { ClusterAuditEvent, AlignmentSuggestion, AlignmentReport } from '@/api/admin';
import { uploadApi } from '@/api/upload';
import { echarts } from '@/hooks/useECharts';
import type { CreateNewsRequest, UpdateNewsRequest, NewsItemDTO, AdminUserDTO } from '@/types';
import styles from './AdminPage.module.css';

export function AdminPage() {
  const navigate = useNavigate();
  const role = useAuthStore((s) => s.role);
  const [tab, setTab] = useState<'news' | 'users' | 'cluster' | 'health' | 'alignment'>('news');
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
            <button className={`${styles.tab} ${tab === 'cluster' ? styles.active : ''}`} onClick={() => setTab('cluster')}>聚类质检</button>
            <button className={`${styles.tab} ${tab === 'health' ? styles.active : ''}`} onClick={() => setTab('health')}>采集健康</button>
            <button className={`${styles.tab} ${tab === 'alignment' ? styles.active : ''}`} onClick={() => setTab('alignment')}>跨事件对齐</button>
          </div>
          <button className={styles.backBtn} onClick={handleBack}>返回</button>
        </div>
      </div>
      <div className={styles.content}>
        {tab === 'news' && <NewsAdminTab page={page} setPage={setPage} />}
        {tab === 'users' && <UsersAdminTab />}
        {tab === 'cluster' && <ClusterAuditTab />}
        {tab === 'health' && <FetchHealthTab />}
        {tab === 'alignment' && <AlignmentTab />}
      </div>
    </div>
  );
}

// =======================================================
// 新闻管理
// =======================================================

function NewsAdminTab({ page, setPage }: { page: number; setPage: (p: number) => void }) {
  const queryClient = useQueryClient();
  const { data, isLoading } = useAdminPagedNews(page, 20);
  const [showForm, setShowForm] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [form, setForm] = useState<CreateNewsRequest>(emptyNewsForm());
  const [imageUrl, setImageUrl] = useState('');
  const [uploading, setUploading] = useState(false);

  const deleteMutation = useMutation({
    mutationFn: (id: number) => adminApi.deleteNews(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin', 'news'] }),
  });

  const createMutation = useMutation({
    mutationFn: (data: CreateNewsRequest) => adminApi.createNews(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['admin', 'news'] });
      closeForm();
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: UpdateNewsRequest }) =>
      adminApi.updateNews(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['admin', 'news'] });
      closeForm();
    },
  });

  function openCreate() {
    setEditingId(null);
    setForm(emptyNewsForm());
    setImageUrl('');
    setShowForm(true);
  }

  function openEdit(item: NewsItemDTO) {
    setEditingId(item.id);
    setForm({
      countryCode: item.countryCode,
      title: item.title,
      timeDesc: item.time,
      tag: item.tag,
      severity: item.severity,
      sourceUrl: item.sourceUrl || '',
    });
    setImageUrl(item.sourceUrl || '');
    setShowForm(true);
  }

  function closeForm() {
    setShowForm(false);
    setEditingId(null);
    setForm(emptyNewsForm());
    setImageUrl('');
  }

  async function handleImageUpload(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true);
    try {
      const res = await uploadApi.uploadNewsImage(file);
      if (res.data.success && res.data.fileUrl) {
        setImageUrl(res.data.fileUrl);
        setForm({ ...form, sourceUrl: res.data.fileUrl });
      } else {
        alert('上传失败：' + (res.data.message || '未知错误'));
      }
    } catch (err) {
      alert('上传失败：' + (err as Error).message);
    } finally {
      setUploading(false);
      e.target.value = '';
    }
  }

  function handleSubmit() {
    if (editingId) {
      updateMutation.mutate({ id: editingId, data: form });
    } else {
      createMutation.mutate(form);
    }
  }

  if (isLoading) return <div className={styles.loading}>加载中...</div>;

  return (
    <div>
      <div style={{ marginBottom: 'var(--space-md)' }}>
        <button className={styles.actionBtn} onClick={openCreate}>
          + 创建新闻
        </button>
      </div>

      {showForm && (
        <div style={{ marginBottom: 'var(--space-md)', padding: 'var(--space-md)', background: 'var(--bg-tertiary)', borderRadius: 'var(--radius-md)' }}>
          <div style={{ marginBottom: 'var(--space-sm)', color: 'var(--accent-primary)', fontWeight: 600 }}>
            {editingId ? `编辑新闻 #${editingId}` : '创建新闻'}
          </div>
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
              <option value="POLITICS">政治</option>
              <option value="HEALTH">卫生</option>
              <option value="DEFENSE">防务</option>
              <option value="DISASTER">灾害</option>
              <option value="JUSTICE">司法</option>
              <option value="SPORTS">体育</option>
              <option value="ENTERTAINMENT">娱乐</option>
              <option value="GENERAL">综合</option>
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
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>配图（可选）</label>
            <input type="file" accept="image/*" onChange={handleImageUpload} disabled={uploading} />
            {uploading && <span style={{ marginLeft: 8, color: 'var(--text-secondary)' }}>上传中...</span>}
            {imageUrl && (
              <div style={{ marginTop: 8 }}>
                <img src={imageUrl} alt="preview" style={{ maxWidth: 200, maxHeight: 120, borderRadius: 'var(--radius-sm)' }} />
                <div style={{ fontSize: 'var(--text-xs)', color: 'var(--text-muted)', marginTop: 4 }}>{imageUrl}</div>
              </div>
            )}
          </div>
          <div style={{ marginTop: 'var(--space-sm)', display: 'flex', gap: 'var(--space-sm)' }}>
            <button
              className={styles.saveBtn}
              onClick={handleSubmit}
              disabled={createMutation.isPending || updateMutation.isPending}
            >
              {editingId ? '更新' : '保存'}
            </button>
            <button className={styles.actionBtn} onClick={closeForm}>取消</button>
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
              <td>{TAG_LABELS[item.tag] ?? item.tag}</td>
              <td>{item.severity === 'STBL' ? '稳定' : item.severity === 'WARN' ? '警告' : '危急'}</td>
              <td style={{ display: 'flex', gap: 6 }}>
                <button className={styles.actionBtn} onClick={() => openEdit(item)}>编辑</button>
                <button className={styles.actionBtn} onClick={() => {
                  if (confirm(`确定删除新闻 #${item.id}？`)) deleteMutation.mutate(item.id);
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

const TAG_LABELS: Record<string, string> = {
  TECH: '科技',
  ECONOMY: '经济',
  ENERGY: '能源',
  POLITICS: '政治',
  HEALTH: '卫生',
  DEFENSE: '防务',
  DISASTER: '灾害',
  JUSTICE: '司法',
  SPORTS: '体育',
  ENTERTAINMENT: '娱乐',
  GENERAL: '综合',
};

function emptyNewsForm(): CreateNewsRequest {
  return { countryCode: '', title: '', timeDesc: '', tag: 'TECH', severity: 'STBL', sourceUrl: '' };
}

// =======================================================
// 用户管理
// =======================================================

function UsersAdminTab() {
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

// =======================================================
// 聚类质检：随机抽活跃事件，人工评估归并质量
// =======================================================

const AUDIT_THRESHOLD = 0.28;

function scoreClass(score: number): string {
  if (score >= AUDIT_THRESHOLD + 0.15) return styles.scoreHigh;
  if (score >= AUDIT_THRESHOLD) return styles.scoreMid;
  return styles.scoreLow;
}

function ClusterAuditTab() {
  const [seed, setSeed] = useState(0);
  const { data, isLoading } = useQuery({
    queryKey: ['admin', 'clusterAudit', seed],
    queryFn: async () => (await adminApi.getClusterAudit(8)).data,
  });

  if (isLoading) return <div className={styles.loading}>加载中...</div>;

  return (
    <div>
      <div className={styles.auditToolbar}>
        <span className={styles.auditHint}>
          每个事件列出成员标题与归并得分（阈值 {AUDIT_THRESHOLD}）。得分压着阈值 → 关键词稀释或疑似误归；
          全部远超阈值 → 凝聚良好。判断依据：同一事件内的标题应描述同一件事。
        </span>
        <button className={styles.actionBtn} onClick={() => setSeed((s) => s + 1)}>换一批</button>
      </div>
      {(data || []).map((ev: ClusterAuditEvent) => (
        <div key={ev.eventId} className={styles.auditCard}>
          <div className={styles.auditHeader}>
            <span className={styles.auditTitle}>{ev.title}</span>
            <span className={styles.auditMeta}>
              #{ev.eventId} · {TAG_LABELS[ev.tag] || ev.tag} · {ev.newsCount} 条报道 · {ev.keywordCount} 个关键词
            </span>
          </div>
          <div className={styles.auditMembers}>
            {ev.members.map((m, i) => (
              <div key={i} className={styles.memberRow}>
                <span className={`${styles.memberScore} ${scoreClass(m.score)}`}>{m.score.toFixed(2)}</span>
                <span className={styles.memberTitle}>{m.title}</span>
              </div>
            ))}
          </div>
        </div>
      ))}
      {data && data.length === 0 && <div className={styles.loading}>没有符合条件的活跃事件</div>}
    </div>
  );
}

// =======================================================
// 采集健康：通道状态 / 各源统计 / 最近采集轮
// =======================================================

function epochTime(ms: number): string {
  return new Date(ms).toLocaleTimeString('zh-CN', { hour12: false });
}

function FetchHealthTab() {
  const { data, isLoading } = useQuery({
    queryKey: ['admin', 'fetchHealth'],
    queryFn: async () => (await adminApi.getFetchHealth()).data,
    refetchInterval: 30_000,
  });

  // 采集趋势（落库数据，跨重启）：与面板其余 30 秒自动刷新解耦，5 分钟刷一次足够
  const [trendDays, setTrendDays] = useState(7);
  const { data: trend } = useQuery({
    queryKey: ['admin', 'fetchTrend', trendDays],
    queryFn: async () => (await adminApi.getFetchTrend(trendDays)).data,
    refetchInterval: 300_000,
  });

  const trendRef = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!trend || trend.length === 0 || !trendRef.current) return;
    const chart = echarts.getInstanceByDom(trendRef.current) ?? echarts.init(trendRef.current);
    const sorted = [...trend].sort((a, b) => a.date.localeCompare(b.date));
    chart.setOption({
      backgroundColor: 'transparent',
      tooltip: {
        trigger: 'axis',
        backgroundColor: 'rgba(13,17,23,0.9)',
        borderColor: 'rgba(88,166,255,0.2)',
        textStyle: { color: '#8b949e' },
        valueFormatter: (v: unknown) => `${Number(v ?? 0)} 条`,
      },
      legend: {
        top: 0,
        textStyle: { color: '#8b949e', fontSize: 11 },
        itemWidth: 12,
        itemHeight: 8,
      },
      grid: { left: 36, right: 12, top: 28, bottom: 22 },
      xAxis: {
        type: 'category',
        data: sorted.map((d) => d.date.substring(5)),
        axisLine: { lineStyle: { color: 'rgba(139,148,158,0.25)' } },
        axisLabel: { color: '#8b949e', fontSize: 10 },
        axisTick: { show: false },
      },
      yAxis: {
        type: 'value',
        splitLine: { lineStyle: { color: 'rgba(139,148,158,0.12)' } },
        axisLabel: { color: '#8b949e', fontSize: 10 },
      },
      series: [
        { name: '媒体源', type: 'bar', stack: 'new', data: sorted.map((d) => d.media), barMaxWidth: 26, itemStyle: { color: '#58a6ff' } },
        { name: 'GDELT', type: 'bar', stack: 'new', data: sorted.map((d) => d.gdelt), barMaxWidth: 26, itemStyle: { color: '#d29922' } },
        { name: '国家源', type: 'bar', stack: 'new', data: sorted.map((d) => d.country), barMaxWidth: 26, itemStyle: { color: '#3fb950' } },
      ],
    });
  }, [trend]);

  if (isLoading) return <div className={styles.loading}>加载中...</div>;
  if (!data) return <div className={styles.loading}>暂无健康度数据（等待第一轮采集结束）</div>;

  const s = data.status;
  const recentRounds = [...data.rounds].slice(-10).reverse();
  const sourceEntries = Object.entries(data.sources).sort(
    (a, b) => a[0].localeCompare(b[0])
  );

  return (
    <div>
      {/* 通道状态卡片 */}
      <div className={styles.healthStatusRow}>
        <span className={`${styles.healthChip} ${s.roundInProgress ? styles.chipWarn : styles.chipOk}`}>
          {s.roundInProgress ? '● 采集中' : '○ 空闲'}
        </span>
        <span className={`${styles.healthChip} ${s.gdeltBlocked ? styles.chipBad : styles.chipOk}`}>
          GDELT {s.gdeltBlocked ? `熔断至 ${s.gdeltBlockedUntil}` : '正常'}
        </span>
        <span className={`${styles.healthChip} ${s.proxyCooldown ? styles.chipWarn : styles.chipOk}`}>
          rss2json {s.proxyCooldown ? `冷却至 ${s.proxyCooldownUntil}` : '正常'}
        </span>
        <span className={`${styles.healthChip} ${s.llmAvailable ? styles.chipOk : styles.chipWarn}`}>
          LLM {s.llmAvailable ? `可用（今日 ${s.llmCallsToday} 次）` : '降级中'}
        </span>
      </div>
      {s.llmNote && <p className={styles.healthNote}>LLM 状态：{s.llmNote}</p>}

      {/* 采集趋势（落库，跨重启）：看「采集量从哪天开始掉、掉在哪个通道」 */}
      <div className={styles.auditCard}>
        <div className={styles.auditHeader}>
          <span className={styles.auditTitle}>采集趋势（按天，跨重启）</span>
          <span className={styles.trendRange}>
            {[7, 14].map((d) => (
              <button
                key={d}
                className={`${styles.trendRangeBtn} ${trendDays === d ? styles.trendRangeActive : ''}`}
                onClick={() => setTrendDays(d)}
              >
                {d} 天
              </button>
            ))}
          </span>
        </div>
        <div ref={trendRef} className={styles.trendChart} />
        {(!trend || trend.length === 0) && (
          <p className={styles.healthNote}>暂无趋势数据（fetch_round 落库从 2026-11-07 开始，需要积累）</p>
        )}
      </div>

      {/* 最近采集轮 */}
      <div className={styles.auditCard}>
        <div className={styles.auditHeader}>
          <span className={styles.auditTitle}>最近采集轮（每 30 分钟一轮，自动刷新）</span>
        </div>
        <table className={styles.healthTable}>
          <thead>
            <tr>
              <th>开始时间</th><th>耗时</th><th>媒体源</th><th>GDELT</th>
              <th>国家源</th><th>合计新增</th><th>国家通道</th>
            </tr>
          </thead>
          <tbody>
            {recentRounds.map((r, i) => (
              <tr key={i}>
                <td>{epochTime(r.startAt)}</td>
                <td>{(r.durationMs / 1000).toFixed(0)}s</td>
                <td>{r.mediaNew}</td>
                <td>{r.gdeltNew}</td>
                <td>{r.countryNew}</td>
                <td className={r.totalNew > 0 ? styles.healthNew : ''}>{r.totalNew}</td>
                <td>{r.countryOk} 成功 / {r.countryFailed} 失败</td>
              </tr>
            ))}
            {recentRounds.length === 0 && (
              <tr><td colSpan={7} style={{ textAlign: 'center' }}>暂无轮次记录</td></tr>
            )}
          </tbody>
        </table>
      </div>

      {/* 各源统计 */}
      <div className={styles.auditCard}>
        <div className={styles.auditHeader}>
          <span className={styles.auditTitle}>各源统计（自启动累计）</span>
        </div>
        <table className={styles.healthTable}>
          <thead>
            <tr>
              <th>源</th><th>成功</th><th>失败</th><th>最近成功</th><th>最近失败</th>
            </tr>
          </thead>
          <tbody>
            {sourceEntries.map(([name, st]) => (
              <tr key={name}>
                <td>{name}</td>
                <td>{st.successCount}</td>
                <td className={st.failCount > st.successCount ? styles.healthBad : ''}>{st.failCount}</td>
                <td>{st.lastSuccessAt ?? '—'}</td>
                <td>
                  {st.lastFailAt ? `${st.lastFailAt}${st.lastFailStatus ? ` (HTTP ${st.lastFailStatus})` : ''}` : '—'}
                </td>
              </tr>
            ))}
            {sourceEntries.length === 0 && (
              <tr><td colSpan={5} style={{ textAlign: 'center' }}>暂无源记录</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}

// =======================================================
// 跨事件对齐（P1）：只读扫描，人工评估合并建议的精度
// =======================================================

function AlignmentTab() {
  const [scanSeq, setScanSeq] = useState(0);
  const { data, isLoading, isFetching } = useQuery({
    queryKey: ['admin', 'alignment', scanSeq],
    // 首次走服务端缓存，点「重新扫描」才强制重算
    queryFn: async () =>
      (await adminApi.getAlignmentSuggestions({ days: 14, threshold: 0.75, refresh: scanSeq > 0 })).data,
  });

  if (isLoading) return <div className={styles.loading}>扫描中（首次约数秒）…</div>;

  const report = data as AlignmentReport | undefined;
  const list: AlignmentSuggestion[] = report?.suggestions || [];

  return (
    <div>
      <div className={styles.auditToolbar}>
        <span className={styles.auditHint}>
          P1 只读验证：按「主体国」而非国家字段划分候选，向量余弦 ≥ 0.78 → 高置信（共享锚点只在排序时加分，
          不再作为硬门）；{report?.threshold ?? 0.75}~0.78 → 模糊带。<b>本页不合并任何数据</b>，只用于评估误并率。
        </span>
        <button className={styles.actionBtn} disabled={isFetching} onClick={() => setScanSeq((n) => n + 1)}>
          {isFetching ? '扫描中…' : '重新扫描'}
        </button>
      </div>

      {report && (
        <div className={styles.alignStats}>
          <span className={styles.alignStat}>扫描事件 <strong>{report.scannedEvents}</strong></span>
          <span className={styles.alignStat}>跨主体国候选 <strong>{report.crossCountryPairs}</strong> 对</span>
          <span className={styles.alignStat}>向量通过 <strong>{report.passedVector}</strong> 对</span>
          <span className={styles.alignStat}>高置信 <strong>{report.highCount}</strong></span>
          <span className={styles.alignStat}>模糊带 <strong>{report.fuzzyCount}</strong></span>
          {report.skippedNoVector > 0 && (
            <span className={styles.alignStat}>无向量跳过 <strong>{report.skippedNoVector}</strong></span>
          )}
          <span className={styles.alignStat}>
            扫描于 {new Date(report.scannedAt).toLocaleTimeString('zh-CN', { hour12: false })}
          </span>
        </div>
      )}

      {report?.truncated && (
        <div className={styles.alignWarn}>
          事件数超过单次上限（5000），本次只扫描了最近的一部分。缩小回看天数可提高覆盖完整性。
        </div>
      )}

      {list.map((s) => (
        <div key={`${s.viewAId}-${s.viewBId}`} className={styles.auditCard}>
          <div className={styles.alignCardHeader}>
            <span className={`${styles.verdictChip} ${s.verdict === 'HIGH' ? styles.verdictHigh : styles.verdictFuzzy}`}>
              {s.verdict === 'HIGH'
                ? (s.sharedAnchors.length > 0 ? '高置信·锚点确认' : '高置信·纯向量')
                : '模糊带'}
            </span>
            <span className={styles.alignScore}>{s.score.toFixed(2)}</span>
            <span className={styles.anchorList}>
              {s.sharedAnchors.length > 0
                ? s.sharedAnchors.map((a) => <span key={a} className={styles.anchorChip}>{a}</span>)
                : <span className={styles.alignNoAnchor}>无共享锚点</span>}
            </span>
          </div>
          <div className={styles.alignPair}>
            <AlignmentSide viewId={s.viewAId} title={s.viewATitle} country={s.viewACountry}
                           subject={s.viewASubject} basis={s.viewASubjectBasis} tag="A" />
            <AlignmentSide viewId={s.viewBId} title={s.viewBTitle} country={s.viewBCountry}
                           subject={s.viewBSubject} basis={s.viewBSubjectBasis} tag="B" />
          </div>
        </div>
      ))}

      {report && list.length === 0 && (
        <div className={styles.loading}>
          近 {report.days} 天没有达到阈值的跨国家事件对。可能是数据量不足（当前多数新闻来自单一通道），
          也可能阈值偏高。
        </div>
      )}
    </div>
  );
}

function AlignmentSide({ viewId, title, country, subject, basis, tag }: {
  viewId: number; title: string; country: string | null;
  subject: string | null; basis: string; tag: string;
}) {
  const mismatch = country && subject && country !== subject;
  return (
    <div className={styles.alignSide}>
      <span className={styles.alignSideTag}>{tag}</span>
      <span className={styles.alignSideCountry}>
        #{viewId} · {country ?? '—'}
        {mismatch && <span className={styles.alignSubject}> → 主体 {subject}（{basis}）</span>}
        {!mismatch && subject && <span className={styles.alignSubject}>（{basis}）</span>}
      </span>
      <span className={styles.alignSideTitle}>{title}</span>
    </div>
  );
}
