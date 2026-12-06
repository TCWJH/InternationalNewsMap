import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { NewsAdminTab } from './NewsAdminTab';
import { UsersAdminTab } from './UsersAdminTab';
import { ClusterAuditTab } from './ClusterAuditTab';
import { FetchHealthTab } from './FetchHealthTab';
import { AlignmentTab } from './AlignmentTab';
import styles from './AdminPage.module.css';

type AdminTab = 'news' | 'users' | 'cluster' | 'health' | 'alignment';

/** 管理面板外壳：Tab 切换 + 权限门卫，各 Tab 实现在同目录子组件中 */
export function AdminPage() {
  const navigate = useNavigate();
  const role = useAuthStore((s) => s.role);
  const [tab, setTab] = useState<AdminTab>('news');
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
