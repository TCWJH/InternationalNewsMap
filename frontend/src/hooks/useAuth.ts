import { useAuthStore } from '@/stores/authStore';

export function useAuth() {
  const {
    isAuthenticated,
    username,
    role,
    profile,
    loading,
    checkStatus,
    loadCsrf,
    login,
    logout,
    register,
    fetchProfile,
    updateProfile,
  } = useAuthStore();

  return {
    isAuthenticated,
    username,
    role,
    profile,
    loading,
    checkStatus,
    loadCsrf,
    login,
    logout,
    register,
    fetchProfile,
    updateProfile,
  };
}
