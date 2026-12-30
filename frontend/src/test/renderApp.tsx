import { QueryClientProvider } from "@tanstack/react-query";
import { render } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import type { AuthUser } from "../api/types";
import { AppContent, createAppQueryClient } from "../App";

export const adminUserFixture: AuthUser = {
  id: 1,
  username: "administrator",
  firstName: "Admin",
  email: "admin@foo.bar",
  enabled: true,
  accountLocked: false,
  version: 0,
  roles: ["ROLE_ADMIN"],
};

export function renderApp(initialEntries: string[]) {
  const client = createAppQueryClient();
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={initialEntries}>
        <AppContent />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}
