import { useState } from 'react';
import { TAG_LABELS_SHORT as TAG_LABELS } from '@/data/tagLabels';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useAdminPagedNews } from '@/hooks/useAdminData';
import { adminApi } from '@/api/admin';
import { uploadApi } from '@/api/upload';
import type { CreateNewsRequest, UpdateNewsRequest, NewsItemDTO } from '@/types';
import styles from './AdminPage.module.css';

function emptyNewsForm(): CreateNewsRequest {
  return { countryCode: '', title: '', timeDesc: '', tag: 'TECH', severity: 'STBL', sourceUrl: '' };
}

export function NewsAdminTab({ page, setPage }: { page: number; setPage: (p: number) => void }) {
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
