import { useEffect, type RefObject } from 'react';

/**
 * 弹窗焦点圈定（focus trap）：
 * active 期间拦截 Tab 键，把焦点循环限制在 container 内部的可聚焦元素中，
 * 防止 Tab 跑到被弹窗遮住的背景元素上。
 */
export function useFocusTrap(active: boolean, containerRef: RefObject<HTMLElement | null>) {
  useEffect(() => {
    if (!active) return;

    const getFocusables = (): HTMLElement[] => {
      const root = containerRef.current;
      if (!root) return [];
      return Array.from(
        root.querySelectorAll<HTMLElement>(
          'a[href], button:not([disabled]), input:not([disabled]), select, textarea, [tabindex]:not([tabindex="-1"])',
        ),
      ).filter((el) => el.offsetParent !== null);
    };

    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key !== 'Tab') return;
      const root = containerRef.current;
      const focusables = getFocusables();
      if (focusables.length === 0 || !root) return;
      const first = focusables[0];
      const last = focusables[focusables.length - 1];
      const current = document.activeElement as HTMLElement | null;

      if (e.shiftKey) {
        // 反向：在第一个元素上再 Shift+Tab → 跳到最后
        if (current === first || !root.contains(current)) {
          e.preventDefault();
          last.focus();
        }
      } else {
        // 正向：在最后一个元素上再 Tab → 回到第一个
        if (current === last || !root.contains(current)) {
          e.preventDefault();
          first.focus();
        }
      }
    };

    document.addEventListener('keydown', handleKeyDown, true);
    return () => document.removeEventListener('keydown', handleKeyDown, true);
  }, [active, containerRef]);
}
