"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { hasToken } from "@/lib/api";
import { SKIP_WHEN_LOGGED_IN } from "@/lib/loggedIn";

export default function SkipWhenLoggedIn() {
  const router = useRouter();

  // the script doesn't run again when Back returns here
  useEffect(() => {
    if (hasToken()) router.replace("/projects");
  }, [router]);

  return <script dangerouslySetInnerHTML={{ __html: SKIP_WHEN_LOGGED_IN }} />;
}
