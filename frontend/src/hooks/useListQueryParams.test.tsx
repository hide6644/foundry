import { act, renderHook } from "@testing-library/react";
import type { ReactNode } from "react";
import { MemoryRouter, useLocation } from "react-router";
import { describe, expect, it } from "vitest";
import { useListQueryParams } from "./useListQueryParams";

const FILTER_KEYS = ["username", "email"] as const;
const SORTABLE_FIELDS = ["username", "email", "enabled"] as const;

function createWrapper(initialEntry: string) {
  return function Wrapper({ children }: { children: ReactNode }) {
    return <MemoryRouter initialEntries={[initialEntry]}>{children}</MemoryRouter>;
  };
}

function useHarness() {
  const params = useListQueryParams({
    filterKeys: FILTER_KEYS,
    sortableFields: SORTABLE_FIELDS,
    defaultSortField: "username",
    defaultPageSize: 10,
    allowedPageSizes: [5, 10, 20, 50],
  });
  const location = useLocation();
  return { ...params, search: location.search };
}

describe("useListQueryParams", () => {
  it("falls back to defaults for missing or invalid query values", () => {
    const { result } = renderHook(() => useHarness(), {
      wrapper: createWrapper("/users?page=-3&size=999&sort=password,desc"),
    });

    expect(result.current.page).toBe(1);
    expect(result.current.size).toBe(10);
    expect(result.current.sortField).toBe("username");
    expect(result.current.sortDirection).toBe("desc");
    expect(result.current.sort).toBe("username,desc");
    expect(result.current.filters).toEqual({ username: "", email: "" });
  });

  it("updates page, size, sort, and filters while resetting page to 1 and omitting defaults", () => {
    const { result } = renderHook(() => useHarness(), {
      wrapper: createWrapper("/users"),
    });

    act(() => {
      result.current.setPage(3);
    });
    expect(result.current.page).toBe(3);
    expect(result.current.search).toBe("?page=3");

    act(() => {
      result.current.setSize(20);
    });
    expect(result.current.page).toBe(1);
    expect(result.current.size).toBe(20);
    expect(result.current.search).toBe("?size=20");

    act(() => {
      result.current.toggleSort("email");
    });
    expect(result.current.sort).toBe("email,asc");
    expect(result.current.search).toBe("?size=20&sort=email%2Casc");

    act(() => {
      result.current.toggleSort("email");
    });
    expect(result.current.sort).toBe("email,desc");

    act(() => {
      result.current.setFilters({ username: "  alice  " });
    });
    expect(result.current.filters.username).toBe("alice");
    expect(result.current.page).toBe(1);
    expect(result.current.search).toContain("username=alice");

    act(() => {
      result.current.resetFilters();
    });
    expect(result.current.filters).toEqual({ username: "", email: "" });
    expect(result.current.size).toBe(20);
    expect(result.current.sort).toBe("email,desc");

    act(() => {
      result.current.setSize(10);
    });
    act(() => {
      result.current.toggleSort("username");
    });
    expect(result.current.search).toBe("");
  });
});
