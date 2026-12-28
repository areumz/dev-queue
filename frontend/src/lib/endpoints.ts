import { api, resetCsrf } from "./api";
import type {
  Article,
  ArticleRequest,
  Category,
  HomeStats,
  MailStatus,
  Me,
  PopupWord,
  ProfileRequest,
  ReadStatus,
  SignupRequest,
  Vocabulary,
  VocabularyListItem,
  VocabularyRequest,
} from "./types";

type MailResult = { status: MailStatus };
type Mail = { mail: MailResult };

// 세션이 바뀌면 서버가 CSRF 토큰을 바꾸므로 끝난 뒤 버린다
const resetAfter = async <T>(p: Promise<T>): Promise<T> => {
  try {
    return await p;
  } finally {
    resetCsrf();
  }
};

export const me = () => api<Me>("GET", "/api/me");
export const login = (username: string, password: string) =>
  resetAfter(api<{ id: number; username: string; nickname: string }>("POST", "/api/login", { username, password }));
export const logout = () => resetAfter(api<void>("POST", "/api/logout"));
export const signup = (req: SignupRequest) =>
  api<{ id: number; username: string; mail: MailResult }>("POST", "/api/signup", req);

export const articles = (category?: Category) =>
  api<Article[]>("GET", category ? `/api/articles?category=${category}` : "/api/articles");
export const article = (id: number) => api<Article>("GET", `/api/articles/${id}`);
export const lookup = (url: string) =>
  api<{ found: boolean; articleId: number | null }>("GET", `/api/articles/lookup?url=${encodeURIComponent(url)}`);
export const createArticle = (req: ArticleRequest) => api<Article>("POST", "/api/articles", req);
export const updateArticle = (id: number, req: ArticleRequest) => api<void>("PUT", `/api/articles/${id}`, req);
export const deleteArticle = (id: number) => api<void>("DELETE", `/api/articles/${id}`);
export const setStatus = (id: number, status: ReadStatus) => api<void>("PUT", `/api/articles/${id}/status`, { status });
export const setMemo = (id: number, memo: string) => api<void>("PUT", `/api/articles/${id}/memo`, { memo });

export const vocabularies = (p: { memorized?: boolean; q?: string; sort?: "NEWEST" | "OLDEST" | "ALPHA" } = {}) => {
  const qs = new URLSearchParams();
  if (p.memorized !== undefined) qs.set("memorized", String(p.memorized));
  if (p.q) qs.set("q", p.q);
  if (p.sort) qs.set("sort", p.sort);
  const s = qs.toString();
  return api<VocabularyListItem[]>("GET", `/api/vocabularies${s ? `?${s}` : ""}`);
};
export const articleWords = (id: number) => api<Vocabulary[]>("GET", `/api/articles/${id}/vocabularies`);
export const addWord = (articleId: number, req: VocabularyRequest) =>
  api<Vocabulary>("POST", `/api/articles/${articleId}/vocabularies`, req);
export const updateWord = (id: number, req: VocabularyRequest) => api<void>("PUT", `/api/vocabularies/${id}`, req);
export const toggleWord = (id: number) => api<void>("POST", `/api/vocabularies/${id}/toggle`);
export const deleteWord = (id: number) => api<void>("DELETE", `/api/vocabularies/${id}`);

export const popup = () => api<PopupWord[]>("GET", "/api/popup");
export const confirmPopup = (ids: number[]) => api<void>("POST", "/api/popup/confirm", { ids });
export const homeStats = () => api<HomeStats>("GET", "/api/stats/home");

// 계정
export const verifyEmailInfo = (token: string) =>
  api<{ account: string }>("GET", `/api/verify-email?token=${encodeURIComponent(token)}`);
export const verifyEmail = (token: string) => api<void>("POST", "/api/verify-email", { token });
export const resendVerification = () => api<Mail>("POST", "/api/me/email/resend");
export const forgotPassword = (email: string) => api<void>("POST", "/api/forgot-password", { email });
export const checkResetToken = (token: string) =>
  api<void>("GET", `/api/reset-password?token=${encodeURIComponent(token)}`);
export const resetPassword = (token: string, newPassword: string) =>
  api<void>("POST", "/api/reset-password", { token, newPassword });
export const changePassword = (currentPassword: string, newPassword: string) =>
  api<void>("PUT", "/api/me/password", { currentPassword, newPassword });
export const updateProfile = (req: ProfileRequest) =>
  api<{ emailChanged: boolean; mail: MailResult | null }>("PUT", "/api/me", req);
export const withdraw = (req: { password?: string; confirmPhrase?: string }) =>
  resetAfter(api<void>("POST", "/api/me/withdraw", req));
export const startGoogleLink = () => api<void>("POST", "/api/me/google/link");
