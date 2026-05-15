"use client";

import { Suspense, useEffect } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Gavel, Loader2 } from "lucide-react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { OAuthLoginButtons } from "@/components/auth/OAuthLoginButtons";
import {
  startOAuthLink,
  toBackendUrl,
  type OAuthProvider,
} from "@/lib/api/oauth";
import { loginSchema, type LoginFormValues } from "@/lib/validations/userSchema";
import { useLogin } from "@/lib/hooks/useLogin";
import { ApiError } from "@/types/api";

function isOAuthProvider(value: string | null): value is OAuthProvider {
  return value === "google" || value === "naver";
}

function LoginPageContent() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const { mutate: loginMutate, isPending } = useLogin();
  const oauthConflictProvider = isOAuthProvider(
    searchParams.get("oauthConflictProvider"),
  )
    ? searchParams.get("oauthConflictProvider") as OAuthProvider
    : null;

  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
  });

  useEffect(() => {
    const email = searchParams.get("email");
    if (email) {
      setValue("email", email);
    }
  }, [searchParams, setValue]);

  const onSubmit = (values: LoginFormValues) => {
    loginMutate(values, {
      onSuccess: async (me) => {
        if (oauthConflictProvider) {
          try {
            const { authorizationUrl } = await startOAuthLink(oauthConflictProvider);
            toast.success("로그인되었습니다. 소셜 계정 연동을 이어갑니다.");
            window.location.assign(toBackendUrl(authorizationUrl));
          } catch {
            toast.error("로그인은 되었지만 소셜 연동을 시작하지 못했습니다.");
            router.replace("/");
          }
          return;
        }

        toast.success(`${me.nickname}님, 환영합니다!`);
        router.replace("/");
      },
      onError: (err) => {
        if (err instanceof ApiError) {
          toast.error(err.message);
        } else {
          toast.error("로그인 중 오류가 발생했습니다.");
        }
      },
    });
  };

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-muted/30 px-4">
      <div className="mb-8 flex flex-col items-center gap-2">
        <Gavel className="h-10 w-10 text-[var(--color-brand-500)]" />
        <span className="text-2xl font-bold">경매 플랫폼</span>
      </div>

      <Card className="w-full max-w-sm">
        <CardHeader className="text-center">
          <CardTitle className="text-xl">로그인</CardTitle>
          <CardDescription>
            {oauthConflictProvider
              ? "기존 계정 비밀번호로 로그인하면 소셜 계정을 연동합니다"
              : "이메일과 비밀번호를 입력해 주세요"}
          </CardDescription>
        </CardHeader>

        <form onSubmit={handleSubmit(onSubmit)}>
          <CardContent className="flex flex-col gap-4 pb-4">
            {/* 이메일 */}
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="email">이메일</Label>
              <Input
                id="email"
                type="email"
                placeholder="example@email.com"
                autoComplete="email"
                {...register("email")}
              />
              {errors.email && (
                <p className="text-xs text-destructive">{errors.email.message}</p>
              )}
            </div>

            {/* 비밀번호 */}
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="password">비밀번호</Label>
              <Input
                id="password"
                type="password"
                placeholder="비밀번호 입력"
                autoComplete="current-password"
                {...register("password")}
              />
              {errors.password && (
                <p className="text-xs text-destructive">{errors.password.message}</p>
              )}
            </div>
          </CardContent>

          <CardFooter className="flex flex-col gap-3">
            <Button type="submit" className="w-full" disabled={isPending}>
              {isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
              로그인
            </Button>
            <div className="flex w-full items-center gap-3 text-xs text-muted-foreground">
              <span className="h-px flex-1 bg-border" />
              <span>또는</span>
              <span className="h-px flex-1 bg-border" />
            </div>
            <OAuthLoginButtons />
            <p className="text-sm text-center text-muted-foreground">
              계정이 없으신가요?{" "}
              <Link
                href="/signup"
                className="font-medium text-foreground underline-offset-4 hover:underline"
              >
                회원가입
              </Link>
            </p>
          </CardFooter>
        </form>
      </Card>
    </div>
  );
}

export default function LoginPage() {
  return (
    <Suspense
      fallback={
        <div className="flex min-h-screen items-center justify-center bg-muted/30">
          <Loader2 className="h-8 w-8 animate-spin text-muted-foreground" />
        </div>
      }
    >
      <LoginPageContent />
    </Suspense>
  );
}
