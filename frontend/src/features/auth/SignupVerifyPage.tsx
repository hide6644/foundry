import { useEffect, useRef } from "react";
import { useTranslation } from "react-i18next";
import { useNavigate, useSearchParams } from "react-router";
import { apiClient } from "../../api/client";
import { extractApiError } from "../../api/types";
import { useFlashMessages } from "../../components/common/FlashMessageContext";
import { AppLayout } from "../../components/layout/AppLayout";
import { Card, CardContent, CardHeader, CardTitle } from "../../components/ui/Card";
import { useAuth } from "./AuthProvider";

export function SignupVerifyPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const { setUser } = useAuth();
  const { pushMessage } = useFlashMessages();
  const executedRef = useRef(false);

  useEffect(() => {
    if (executedRef.current) {
      return;
    }
    executedRef.current = true;

    const username = searchParams.get("username")?.trim() ?? "";
    const token = searchParams.get("token")?.trim() ?? "";

    // MIG-01: Reject empty/missing token immediately
    if (!username || !token) {
      pushMessage("error", t("auth.verify.invalidToken"));
      navigate("/login", { replace: true });
      return;
    }

    apiClient
      .POST("/api/auth/signup/verify", {
        body: { username, token },
      })
      .then(({ data, error }) => {
        if (error || !data) {
          const apiError = extractApiError(error, t("auth.verify.invalidToken"));
          pushMessage("error", apiError.message);
          navigate("/login", { replace: true });
          return;
        }
        setUser(data);
        pushMessage("success", t("auth.verify.success"));
        navigate("/", { replace: true });
      })
      .catch(() => {
        pushMessage("error", t("auth.verify.invalidToken"));
        navigate("/login", { replace: true });
      });
  }, [navigate, pushMessage, searchParams, setUser, t]);

  return (
    <AppLayout title={t("auth.verify.title")}>
      <div className="mx-auto max-w-md py-12">
        <Card>
          <CardHeader>
            <CardTitle>{t("auth.verify.heading")}</CardTitle>
          </CardHeader>
          <CardContent>
            <p className="text-sm text-slate-600">{t("app.loading")}</p>
          </CardContent>
        </Card>
      </div>
    </AppLayout>
  );
}
