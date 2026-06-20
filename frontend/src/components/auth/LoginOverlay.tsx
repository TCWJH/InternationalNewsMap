import { useState, useEffect } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useAuthStore } from '@/stores/authStore';
import { captchaApi, fetchAndSaveCsrf } from '@/api/client';
import { authApi } from '@/api/client';
import styles from './LoginOverlay.module.css';

export function LoginOverlay() {
  const isOpen = useUiStore((s) => s.isLoginOpen);
  const closeLogin = useUiStore((s) => s.closeLogin);
  const login = useAuthStore((s) => s.login);
  const register = useAuthStore((s) => s.register);
  const loading = useAuthStore((s) => s.loading);

  const [tab, setTab] = useState<'login' | 'register' | 'code'>('login');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [captchaCode, setCaptchaCode] = useState('');
  const [captchaKey, setCaptchaKey] = useState('');
  const [captchaImg, setCaptchaImg] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [error, setError] = useState('');

  // 免密登录
  const [codeType, setCodeType] = useState<'email' | 'phone'>('email');
  const [codeIdentifier, setCodeIdentifier] = useState('');
  const [verifyCode, setVerifyCode] = useState('');
  const [codeCountdown, setCodeCountdown] = useState(0);

  // 验证码倒计时
  useEffect(() => {
    if (codeCountdown <= 0) return;
    const timer = setTimeout(() => setCodeCountdown(codeCountdown - 1), 1000);
    return () => clearTimeout(timer);
  }, [codeCountdown]);

  // 加载验证码
  const loadCaptcha = async () => {
    try {
      const res = await captchaApi.getCaptcha();
      setCaptchaKey(res.data.captchaKey);
      setCaptchaImg(res.data.captchaImage);
    } catch {
      setError('验证码加载失败');
    }
  };

  useEffect(() => {
    if (isOpen) {
      loadCaptcha();
      fetchAndSaveCsrf();
      setError('');
    }
  }, [isOpen]);

  // 登录
  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    const success = await login(username, password, captchaKey, captchaCode, rememberMe);
    if (success) {
      closeLogin();
    } else {
      setError('登录失败，请检查用户名、密码和验证码');
      loadCaptcha();
    }
  };

  // 注册
  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    const errMsg = await register(username, password, email || undefined, phone || undefined);
    if (errMsg) {
      setError(errMsg);
      loadCaptcha();
    } else {
      setError('');
      setTab('login');
      setCaptchaCode('');
    }
  };

  // 发送验证码
  const handleSendCode = async () => {
    if (!codeIdentifier.trim()) {
      setError('请输入邮箱或手机号');
      return;
    }
    try {
      await fetchAndSaveCsrf();
      await authApi.sendVerifyCode({ type: codeType, identifier: codeIdentifier });
      setCodeCountdown(60);
      setError('');
    } catch {
      setError('验证码发送失败');
    }
  };

  // 免密登录
  const handleCodeLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await fetchAndSaveCsrf();
      const res = await authApi.loginWithoutPassword({
        type: codeType,
        identifier: codeIdentifier,
        verifyCode,
      });
      if (res.data.success) {
        await useAuthStore.getState().checkStatus();
        closeLogin();
      } else {
        setError(res.data.message || '免密登录失败');
      }
    } catch {
      setError('免密登录失败');
    }
  };

  return (
    <div className={`${styles.overlay} ${isOpen ? styles.open : ''}`} onClick={closeLogin}>
      <div className={styles.modal} onClick={(e) => e.stopPropagation()}>
        <div className={styles.header}>
          <span className={styles.title}>用户认证</span>
          <span className={styles.closeBtn} onClick={closeLogin}>✕</span>
        </div>

        <div className={styles.tabs}>
          <button className={`${styles.tab} ${tab === 'login' ? styles.active : ''}`} onClick={() => { setTab('login'); setError(''); }}>登录</button>
          <button className={`${styles.tab} ${tab === 'register' ? styles.active : ''}`} onClick={() => { setTab('register'); setError(''); }}>注册</button>
          <button className={`${styles.tab} ${tab === 'code' ? styles.active : ''}`} onClick={() => { setTab('code'); setError(''); }}>免密登录</button>
        </div>

        {tab === 'login' && (
          <form className={styles.form} onSubmit={handleLogin}>
            <div className={styles.inputGroup}>
              <label className={styles.label}>用户名</label>
              <input className={styles.input} value={username} onChange={(e) => setUsername(e.target.value)} required />
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>密码</label>
              <input className={styles.input} type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>验证码</label>
              <div className={styles.captchaRow}>
                <input className={styles.input} style={{ flex: 1 }} value={captchaCode} onChange={(e) => setCaptchaCode(e.target.value)} required />
                {captchaImg && <img className={styles.captchaImg} src={captchaImg} alt="captcha" onClick={loadCaptcha} style={{ cursor: 'pointer' }} />}
              </div>
            </div>
            <label style={{ display: 'flex', alignItems: 'center', gap: '6px', fontSize: 'var(--text-xs)', color: 'var(--text-secondary)', cursor: 'pointer' }}>
              <input type="checkbox" checked={rememberMe} onChange={(e) => setRememberMe(e.target.checked)} />
              记住我 (7天)
            </label>
            {error && <div className={styles.error}>{error}</div>}
            <button className={styles.submitBtn} type="submit" disabled={loading}>
              {loading ? '登录中...' : '登录'}
            </button>
          </form>
        )}

        {tab === 'register' && (
          <form className={styles.form} onSubmit={handleRegister}>
            <div className={styles.inputGroup}>
              <label className={styles.label}>用户名</label>
              <input className={styles.input} value={username} onChange={(e) => setUsername(e.target.value)} required />
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>密码</label>
              <input className={styles.input} type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>邮箱 (选填)</label>
              <input className={styles.input} type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>电话 (选填)</label>
              <input className={styles.input} value={phone} onChange={(e) => setPhone(e.target.value)} />
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>验证码</label>
              <div className={styles.captchaRow}>
                <input className={styles.input} style={{ flex: 1 }} value={captchaCode} onChange={(e) => setCaptchaCode(e.target.value)} required />
                {captchaImg && <img className={styles.captchaImg} src={captchaImg} alt="captcha" onClick={loadCaptcha} />}
              </div>
            </div>
            {error && <div className={styles.error}>{error}</div>}
            <button className={styles.submitBtn} type="submit" disabled={loading}>
              {loading ? '注册中...' : '注册'}
            </button>
          </form>
        )}

        {tab === 'code' && (
          <form className={styles.form} onSubmit={handleCodeLogin}>
            <div className={styles.inputGroup}>
              <label className={styles.label}>类型</label>
              <div style={{ display: 'flex', gap: '8px' }}>
                <button type="button" className={`${styles.tab} ${codeType === 'email' ? styles.active : ''}`} onClick={() => setCodeType('email')}>邮箱</button>
                <button type="button" className={`${styles.tab} ${codeType === 'phone' ? styles.active : ''}`} onClick={() => setCodeType('phone')}>电话</button>
              </div>
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>{codeType === 'email' ? '邮箱' : '电话'}</label>
              <input
                className={styles.input}
                type={codeType === 'email' ? 'email' : 'tel'}
                placeholder={codeType === 'email' ? '输入邮箱' : '输入手机号'}
                value={codeIdentifier}
                onChange={(e) => setCodeIdentifier(e.target.value)}
                required
              />
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>验证码</label>
              <div className={styles.captchaRow}>
                <input
                  className={styles.input}
                  style={{ flex: 1 }}
                  placeholder="验证码"
                  value={verifyCode}
                  onChange={(e) => setVerifyCode(e.target.value)}
                  required
                />
                <button
                  type="button"
                  className={styles.submitBtn}
                  style={{ fontSize: 'var(--text-xs)', padding: '6px 12px', minWidth: '80px' }}
                  onClick={handleSendCode}
                  disabled={codeCountdown > 0}
                >
                  {codeCountdown > 0 ? `${codeCountdown}秒` : '发送'}
                </button>
              </div>
            </div>
            {error && <div className={styles.error}>{error}</div>}
            <button className={styles.submitBtn} type="submit">登录</button>
          </form>
        )}
      </div>
    </div>
  );
}