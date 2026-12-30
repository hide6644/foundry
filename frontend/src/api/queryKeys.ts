export const queryKeys = {
  auth: {
    me: ["auth", "me"] as const,
  },
  admin: {
    summary: ["admin", "summary"] as const,
    activeUsers: ["admin", "active-users"] as const,
    roles: ["admin", "roles"] as const,
    users: {
      all: ["admin", "users"] as const,
      list: (params: {
        usernameQuery: string;
        emailQuery: string;
        page: number;
        size: number;
        sort: string;
      }) => ["admin", "users", params] as const,
      detail: (id: number) => ["admin", "users", id] as const,
    },
  },
};
