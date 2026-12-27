import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { BrowserRouter } from "react-router";
import { ErrorBoundary } from "./components/common/ErrorBoundary";
import { FlashMessageProvider } from "./components/common/FlashMessageContext";
import { AuthProvider } from "./features/auth/AuthProvider";
import { AppRoutes } from "./routes/AppRoutes";

export function createAppQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
        refetchOnWindowFocus: false,
      },
    },
  });
}

const defaultQueryClient = createAppQueryClient();

export function AppContent() {
  return (
    <ErrorBoundary>
      <FlashMessageProvider>
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </FlashMessageProvider>
    </ErrorBoundary>
  );
}

export default function App() {
  return (
    <QueryClientProvider client={defaultQueryClient}>
      <BrowserRouter>
        <AppContent />
      </BrowserRouter>
    </QueryClientProvider>
  );
}
