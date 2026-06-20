import { Header } from './Header';
import { Sidebar } from './Sidebar';
import { BottomTicker } from './BottomTicker';
import styles from './AppLayout.module.css';

interface AppLayoutProps {
  children: React.ReactNode;
}

export function AppLayout({ children }: AppLayoutProps) {
  return (
    <div className={styles.layout}>
      <Header />
      <Sidebar />
      <main className={styles.main}>{children}</main>
      <BottomTicker />
    </div>
  );
}
