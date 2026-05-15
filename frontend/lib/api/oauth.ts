import { apiFetch } from "./client";
import type { ApiResponse } from "@/types/api";

const BASE_URL = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

export type OAuthProvider = "google" | "naver";

interface OAuthLinkStartResponse {
  authorizationUrl: string;
}

export function getOAuthLoginUrl(provider: OAuthProvider): string {
  return `${BASE_URL}/oauth2/authorization/${provider}`;
}

export function toBackendUrl(path: string): string {
  if (path.startsWith("http://") || path.startsWith("https://")) {
    return path;
  }
  return `${BASE_URL}${path}`;
}

export async function startOAuthLink(
  provider: OAuthProvider,
): Promise<OAuthLinkStartResponse> {
  const res = await apiFetch.post<ApiResponse<OAuthLinkStartResponse>>(
    `/api/oauth/${provider}/link/start`,
  );
  return res.result;
}
