import { createContext, useContext, useEffect, useState, type PropsWithChildren } from 'react';
import { authApi, tokenStore } from '../api/client';
import type { LoginRequest, RegisterRequest, UserResponse } from '../api/types';

interface AuthContextValue {
  user: UserResponse | null;
  ready: boolean;
  login: (input: LoginRequest) => Promise<void>;
  register: (input: RegisterRequest) => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: PropsWithChildren) {
  const [user, setUser] = useState<UserResponse | null>(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    if (!tokenStore.getAccessToken()) {
      setReady(true);
      return;
    }
    void authApi.me()
      .then(setUser)
      .catch(() => tokenStore.clear())
      .finally(() => setReady(true));
  }, []);

  const login = async (input: LoginRequest) => {
    const tokens = await authApi.login(input);
    tokenStore.setTokens(tokens);
    setUser(await authApi.me());
  };

  const register = async (input: RegisterRequest) => {
    await authApi.register(input);
    await login({ email: input.email, password: input.password });
  };

  const logout = async () => {
    try {
      await authApi.logout();
    } finally {
      tokenStore.clear();
      setUser(null);
    }
  };

  return <AuthContext.Provider value={{ user, ready, login, register, logout }}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return context;
}
