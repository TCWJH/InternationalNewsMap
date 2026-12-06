import { useState, useEffect, useRef, useCallback } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useAuthStore } from '@/stores/authStore';
import { useT } from '@/i18n';
import { captchaApi, fetchAndSaveCsrf, authApi } from '@/api/client';
import styles from './LoginOverlay.module.css';
import { toast } from '@/stores/toastStore';

type CheckState = { status: 'idle' | 'checking' | 'ok' | 'taken' | 'invalid'; message?: string };
type Tab = 'login' | 'register' | 'code';

export function LoginOverlay() {
  const t = useT();
  const isOpen = useUiStore((s) => s.isLoginOpen);
  const closeLogin = useUiStore((s) => s.closeLogin);
  const login = useAuthStore((s) => s.login);
  const register = useAuthStore((s) => s.register);
  const loading = useAuthStore((s) => s.loading);

  const modalRef = useRef<HTMLDivElement>(null);

  const [tab, setTab] = useState<Tab>('login');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [captchaCode, setCaptchaCode] = useState('');
  const [captchaKey, setCaptchaKey] = useState('');
  const [captchaImg, setCaptchaImg] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [error, setError] = useState('');

  // 实时校验状态
  const [usernameCheck, setUsernameCheck] = useState<CheckState>({ status: 'idle' });
  const [emailCheck, setEmailCheck] = useState<CheckState>({ status: 'idle' });
  const [phoneCheck, setPhoneCheck] = useState<CheckState>({ status: 'idle' });

  // 免密登录
  const [codeType, setCodeType] = useState<'email' | 'phone'>('email');
  const [codeIdentifier, setCodeIdentifier] = useState('');
  const [verifyCode, setVerifyCode] = useState('');
  const [codeCountdown, setCodeCountdown] = useState(0);

  // 重置整个表单到初始状态
  const resetForm = useCallback(() => {
    setTab('login');
    setUsername('');
    setPassword('');
    setConfirmPassword('');
    setEmail('');
    setPhone('');
    setCaptchaCode('');
    setCaptchaKey('');
    setCaptchaImg('');
    setRememberMe(false);
    setError('');
    setUsernameCheck({ status: 'idle' });
    setEmailCheck({ status: 'idle' });
    setPhoneCheck({ status: 'idle' });
    setCodeType('email');
    setCodeIdentifier('');
    setVerifyCode('');
    setCodeCountdown(0);
  }, []);

  // 切换 tab 时清空表单（保留验证码）
  const switchTab = (newTab: Tab) => {
    setTab(newTab);
    setUsername('');
    setPassword('');
    setConfirmPassword('');
    setEmail('');
    setPhone('');
    setCaptchaCode('');
    setError('');
    setUsernameCheck({ status: 'idle' });
    setEmailCheck({ status: 'idle' });
    setPhoneCheck({ status: 'idle' });
    setCodeIdentifier('');
    setVerifyCode('');
    setCodeCountdown(0);
  };

  // 验证码倒计时
  useEffect(() => {
    if (codeCountdown <= 0) return;
    const timer = setTimeout(() => setCodeCountdown(codeCountdown - 1), 1000);
    return () => clearTimeout(timer);
  }, [codeCountdown]);

  // 加载验证码（useCallback 稳定化，供 effect 依赖）
  const loadCaptcha = useCallback(async () => {
    try {
      const res = await captchaApi.getCaptcha();
      setCaptchaKey(res.data.captchaKey);
      setCaptchaImg(res.data.captchaImage);
    } catch {
      setError('验证码加载失败');
    }
  }, []);

  // 打开时彻底重置表单（渲染期调整模式，避免 effect 内同步 setState）
  const [wasOpen, setWasOpen] = useState(isOpen);
  if (wasOpen !== isOpen) {
    setWasOpen(isOpen);
    if (isOpen) resetForm();
  }

  useEffect(() => {
    if (isOpen) {
      // loadCaptcha/fetchAndSaveCsrf 内的 setState 均发生在 await 之后（异步回调），
      // 编译器无法静态判定同步性，此处豁免
      // eslint-disable-next-line react-hooks/set-state-in-effect
      loadCaptcha();
      fetchAndSaveCsrf();
    }
  }, [isOpen, loadCaptcha]);

  // 点击 backdrop 关闭：使用"死区"判断
  // 距离模态框 60px 以内的点击不关闭（避免误触），只有关闭更远区域才关闭
  const handleOverlayClick = (e: React.MouseEvent<HTMLDivElement>) => {
    if (!modalRef.current) return;
    const rect = modalRef.current.getBoundingClientRect();
    const buffer = 60; // 死区大小（像素）
    const isInDeadZone =
      e.clientX >= rect.left - buffer &&
      e.clientX <= rect.right + buffer &&
      e.clientY >= rect.top - buffer &&
      e.clientY <= rect.bottom + buffer;
    // 死区外（真正空旷处）的点击才关闭
    if (!isInDeadZone) {
      closeLogin();
    }
  };

  // 实时校验用户名
  const checkUsernameAvailability = async (value: string) => {
    const trimmed = value.trim();
    if (!trimmed) {
      setUsernameCheck({ status: 'idle' });
      return;
    }
    if (trimmed.length < 3) {
      setUsernameCheck({ status: 'invalid', message: '用户名至少 3 个字符' });
      return;
    }
    setUsernameCheck({ status: 'checking' });
    try {
      const res = await authApi.checkUsername(trimmed);
      setUsernameCheck(
        res.data.available
          ? { status: 'ok' }
          : { status: 'taken', message: res.data.message }
      );
    } catch {
      setUsernameCheck({ status: 'idle' });
    }
  };

  // 实时校验邮箱
  const checkEmailAvailability = async (value: string) => {
    const trimmed = value.trim();
    if (!trimmed) {
      setEmailCheck({ status: 'idle' });
      return;
    }
    if (!trimmed.match(/^[\w.-]+@[\w.-]+\.[a-zA-Z]{2,}$/)) {
      setEmailCheck({ status: 'invalid', message: '邮箱格式不正确' });
      return;
    }
    setEmailCheck({ status: 'checking' });
    try {
      const res = await authApi.checkEmail(trimmed);
      setEmailCheck(
        res.data.available
          ? { status: 'ok', message: '✓ 可用' }
          : { status: 'taken', message: res.data.message || '已被占用' }
      );
    } catch {
      setEmailCheck({ status: 'idle' });
    }
  };

  // 实时校验手机号
  const checkPhoneAvailability = async (value: string) => {
    const trimmed = value.trim();
    if (!trimmed) {
      setPhoneCheck({ status: 'idle' });
      return;
    }
    if (!trimmed.match(/^1[3-9]\d{9}$/)) {
      setPhoneCheck({ status: 'invalid', message: '手机号格式不正确' });
      return;
    }
    setPhoneCheck({ status: 'checking' });
    try {
      const res = await authApi.checkPhone(trimmed);
      setPhoneCheck(
        res.data.available
          ? { status: 'ok', message: '✓ 可用' }
          : { status: 'taken', message: res.data.message || '已被占用' }
      );
    } catch {
      setPhoneCheck({ status: 'idle' });
    }
  };

  // 登录
  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    const success = await login(username, password, captchaKey, captchaCode, rememberMe);
    if (success) {
      toast(`欢迎回来，${username}`);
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
    if (password.length < 6) {
      setError('密码至少 6 个字符');
      return;
    }
    if (password !== confirmPassword) {
      setError('两次输入的密码不一致');
      return;
    }
    if (usernameCheck.status === 'taken') {
      setError('该用户名已被占用');
      return;
    }
    if (emailCheck.status === 'taken') {
      setError('该邮箱已被占用');
      return;
    }
    if (phoneCheck.status === 'taken') {
      setError('该手机号已被占用');
      return;
    }
    // 注册需要图形验证码（后端强制校验）；验证码一次性消费，失败/成功后都要刷新
    if (!captchaKey || !captchaCode.trim()) {
      setError('请输入图形验证码');
      return;
    }
    const errMsg = await register(username, password, captchaKey, captchaCode, email || undefined, phone || undefined);
    if (errMsg) {
      setError(errMsg);
      loadCaptcha();
    } else {
      setError('');
      setTab('login');
      setCaptchaCode('');
      loadCaptcha();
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
    <div className={`${styles.overlay} ${isOpen ? styles.open : ''}`} onClick={handleOverlayClick}>
      <div className={styles.modal} ref={modalRef}>
        <div className={styles.header}>
          <span className={styles.title}>用户认证</span>
          <span className={styles.closeBtn} onClick={closeLogin}>✕</span>
        </div>

        <div className={styles.tabs}>
          <button className={`${styles.tab} ${tab === 'login' ? styles.active : ''}`} onClick={() => switchTab('login')}>登录</button>
          <button className={`${styles.tab} ${tab === 'register' ? styles.active : ''}`} onClick={() => switchTab('register')}>注册</button>
          <button className={`${styles.tab} ${tab === 'code' ? styles.active : ''}`} onClick={() => switchTab('code')}>免密登录</button>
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
              <label className={styles.label}>用户名 *</label>
              <input
                className={styles.input}
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                onBlur={(e) => checkUsernameAvailability(e.target.value)}
                required
              />
              {usernameCheck.status !== 'idle' && (
                <div style={checkStyle(usernameCheck.status)}>
                  {usernameCheck.status === 'checking' ? t('checkChecking') : usernameCheck.status === 'ok' ? t('nameAvailable') : usernameCheck.message || t('nameTaken')}
                </div>
              )}
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>密码 * (至少 6 位)</label>
              <input className={styles.input} type="password" value={password} onChange={(e) => setPassword(e.target.value)} required minLength={6} />
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>确认密码 *</label>
              <input
                className={styles.input}
                type="password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                required
              />
              {confirmPassword && password !== confirmPassword && (
                <div style={checkStyle('invalid')}>两次输入的密码不一致</div>
              )}
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>邮箱 (选填)</label>
              <input
                className={styles.input}
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                onBlur={(e) => checkEmailAvailability(e.target.value)}
              />
              {emailCheck.status !== 'idle' && (
                <div style={checkStyle(emailCheck.status)}>
                  {emailCheck.status === 'checking' ? t('checkChecking') : emailCheck.status === 'ok' ? t('nameAvailable') : emailCheck.message || t('nameTaken')}
                </div>
              )}
            </div>
            <div className={styles.inputGroup}>
              <label className={styles.label}>电话 (选填)</label>
              <input
                className={styles.input}
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                onBlur={(e) => checkPhoneAvailability(e.target.value)}
              />
              {phoneCheck.status !== 'idle' && (
                <div style={checkStyle(phoneCheck.status)}>
                  {phoneCheck.status === 'checking' ? t('checkChecking') : phoneCheck.status === 'ok' ? t('nameAvailable') : phoneCheck.message || t('nameTaken')}
                </div>
              )}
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

function checkStyle(status: CheckState['status']): React.CSSProperties {
  const colors: Record<CheckState['status'], string> = {
    idle: 'var(--text-muted)',
    checking: 'var(--text-muted)',
    ok: 'var(--color-success)',
    taken: 'var(--color-danger)',
    invalid: 'var(--color-warning)',
  };
  return {
    fontSize: 'var(--text-xs)',
    color: colors[status],
    marginTop: 2,
  };
}
