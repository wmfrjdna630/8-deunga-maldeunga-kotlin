"use client";

import { Button } from "@/components/ui/button";
import { getOAuthLoginUrl, type OAuthProvider } from "@/lib/api/oauth";

const OAUTH_PROVIDERS: Array<{
  provider: OAuthProvider;
  label: string;
  icon: "google" | "naver";
  className: string;
  iconClassName: string;
  iconBoxClassName: string;
}> = [
  {
    provider: "google",
    label: "Google 계정으로 로그인",
    icon: "google",
    className:
      "h-[45px] rounded-[4px] border-[#747775] bg-white px-3 text-sm font-medium leading-5 text-[#1f1f1f] [font-family:Roboto,Arial,sans-serif] hover:bg-[#f8fafd]",
    iconClassName: "left-3",
    iconBoxClassName: "h-[18px] w-[18px]",
  },
  {
    provider: "naver",
    label: "네이버 로그인",
    icon: "naver",
    className:
      "h-12 rounded-lg border-[#03a94d] bg-[#03a94d] text-base font-semibold text-white hover:bg-[#039846]",
    iconClassName: "left-5",
    iconBoxClassName: "h-[18px] w-[18px]",
  },
];

function OAuthProviderIcon({ icon }: { icon: "google" | "naver" }) {
  if (icon === "google") {
    return (
      <svg
        aria-hidden="true"
        className="h-[18px] w-[18px]"
        viewBox="0 0 18 18"
      >
        <path
          fill="#4285F4"
          d="M17.64 9.2c0-.64-.06-1.25-.16-1.84H9v3.48h4.84a4.14 4.14 0 0 1-1.8 2.72v2.26h2.92c1.7-1.57 2.68-3.88 2.68-6.62Z"
        />
        <path
          fill="#34A853"
          d="M9 18c2.43 0 4.47-.8 5.96-2.18l-2.92-2.26c-.8.54-1.84.86-3.04.86-2.34 0-4.33-1.58-5.04-3.72H.94v2.33A9 9 0 0 0 9 18Z"
        />
        <path
          fill="#FBBC05"
          d="M3.96 10.7A5.41 5.41 0 0 1 3.68 9c0-.59.1-1.16.28-1.7V4.97H.94A9 9 0 0 0 0 9c0 1.45.34 2.82.94 4.03l3.02-2.33Z"
        />
        <path
          fill="#EA4335"
          d="M9 3.58c1.32 0 2.5.45 3.44 1.34l2.58-2.58C13.46.89 11.43 0 9 0A9 9 0 0 0 .94 4.97L3.96 7.3C4.67 5.16 6.66 3.58 9 3.58Z"
        />
      </svg>
    );
  }

  return (
    <svg
      aria-hidden="true"
      className="h-[18px] w-[18px]"
      viewBox="0 0 18 18"
      fill="none"
    >
      <path
        fillRule="evenodd"
        clipRule="evenodd"
        d="M12.2045 9.63547L5.53116 0H0V18H5.79552V8.36792L12.4688 18H18V0H12.2045V9.63547Z"
        fill="white"
      />
    </svg>
  );
}

export function OAuthLoginButtons() {
  const handleOAuthLogin = (provider: OAuthProvider) => {
    window.location.assign(getOAuthLoginUrl(provider));
  };

  return (
    <div className="flex w-full flex-col gap-2">
      {OAUTH_PROVIDERS.map(
        ({
          provider,
          label,
          icon,
          className,
          iconClassName,
          iconBoxClassName,
        }) => (
        <Button
          key={provider}
          type="button"
          variant="outline"
          className={`relative w-full justify-center ${className}`}
          onClick={() => handleOAuthLogin(provider)}
        >
          <span
            className={`absolute flex items-center justify-center ${iconClassName} ${iconBoxClassName}`}
          >
            <OAuthProviderIcon icon={icon} />
          </span>
          {label}
        </Button>
        ),
      )}
    </div>
  );
}
