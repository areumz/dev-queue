export type Role = "FRONTEND" | "BACKEND" | "APP" | "WEB" | "FULLSTACK" | "DATA" | "PUBLISHER" | "ETC";
export type Category = "DEV_DOC" | "AI" | "JOB" | "ETC";
export type ReadStatus = "WAITING" | "IN_PROGRESS" | "DONE";
export type MailStatus = "SENT" | "SKIPPED" | "RATE_LIMITED" | "FAILED";

export interface Me {
  id: number;
  username: string;
  nickname: string;
  role: Role | null;
  roleDetail: string | null;
  email: string | null;
  emailVerified: boolean;
  hasPassword: boolean;
  googleLinked: boolean;
}

export interface Article {
  id: number;
  title: string;
  url: string;
  category: { code: Category; label: string };
  memo: string | null;
  status: ReadStatus;
  createdAt: string;
}

export interface Vocabulary {
  id: number;
  word: string;
  meaning: string;
  contextSentence: string | null;
  memorized: boolean;
  articleId: number;
  createdAt: string;
}

export interface VocabularyListItem extends Vocabulary {
  articleTitle: string;
}

export interface PopupWord {
  id: number;
  word: string;
  meaning: string;
  contextSentence: string | null;
  articleId: number;
  articleTitle: string;
  articleHost: string | null;
}

export interface HomeStats {
  totals: { articles: number; done: number; words: number };
  streakDays: number;
  days: { date: string; saved: number; done: number; newWords: number }[];
}

export interface SignupRequest {
  username: string;
  password: string;
  email: string;
  nickname?: string;
  role?: Role;
  roleDetail?: string;
}

export interface ProfileRequest {
  nickname?: string;
  role?: Role;
  roleDetail?: string;
  email?: string;
}

export interface ArticleRequest {
  title: string;
  url: string;
  category: Category;
  memo?: string;
}

export interface VocabularyRequest {
  word: string;
  meaning: string;
  contextSentence?: string;
}
