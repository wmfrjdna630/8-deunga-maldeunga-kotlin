"use client";

import { Suspense, useEffect } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { useQueryClient } from "@tanstack/react-query";
import { Loader2 } from "lucide-react";
import { toast } from "sonner";

import { getMe } from "@/lib/api/user";
import { useAuthStore } from "@/lib/auth/store";

const SUCCESS_MESSAGES: Record<string, string> = {
  login_success: "로그인되었습니다.",
  link_success: "소셜 계정이 연동되었습니다.",
};

const ERROR_MESSAGES: Record<string, string> = {
  OAUTH_EMAIL_CONFLICT: "동일한 이메일의 기존 계정이 있습니다. 해당 계정으로 로그인 시 연동이 계속됩니다.",
  OAUTH_ACCOUNT_ALREADY_LINKED: "이미 연동된 소셜 계정입니다.",
  OAUTH_AUTHENTICATION_FAILED: "소셜 로그인 인증에 실패했습니다.",
  OAUTH_PROFILE_FETCH_FAILED: "소셜 사용자 정보를 불러오지 못했습니다.",
  UNSUPPORTED_OAUTH_PROVIDER: "지원하지 않는 소셜 로그인입니다.",
};

function OAuthCallbackContent() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const queryClient = useQueryClient();
  const login = useAuthStore((s) => s.login);

  useEffect(() => {
    const result = searchParams.get("result");
    const status = searchParams.get("status") ?? "";
    const provider = searchParams.get("provider");
    const email = searchParams.get("email");

    (async () => {
      if (result !== "success") {
        if (status === "OAUTH_EMAIL_CONFLICT") {
          const params = new URLSearchParams();
          if (provider) params.set("oauthConflictProvider", provider);
          if (email) params.set("email", email);
          toast.error("기존 계정 비밀번호로 로그인하면 소셜 계정을 연동합니다.");
          router.replace(`/login?${params.toString()}`);
          return;
        }
        toast.error(ERROR_MESSAGES[status] ?? "소셜 로그인 중 오류가 발생했습니다.");
        router.replace("/login");
        return;
      }

      try {
        const me = await getMe();
        queryClient.setQueryData(["me"], me);
        login({
          userId: me.userId,
          email: me.email,
          nickname: me.nickname,
          permissions: me.permissions,
          role: me.role,
        });
        toast.success(SUCCESS_MESSAGES[status] ?? "처리되었습니다.");
        router.replace(status === "link_success" ? "/profile" : "/");
      } catch {
        toast.error("로그인 상태를 복원하지 못했습니다.");
        router.replace("/login");
      }
    })();
  }, [login, queryClient, router, searchParams]);

  return (
    <div className="flex min-h-screen items-center justify-center bg-muted/30">
      <Loader2 className="h-8 w-8 animate-spin text-muted-foreground" />
    </div>
  );
}

export default function OAuthCallbackPage() {
  return (
    <Suspense
      fallback={
        <div className="flex min-h-screen items-center justify-center bg-muted/30">
          <Loader2 className="h-8 w-8 animate-spin text-muted-foreground" />
        </div>
      }
    >
      <OAuthCallbackContent />
    </Suspense>
  );
}
