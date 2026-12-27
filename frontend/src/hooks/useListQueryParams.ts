import { useCallback, useMemo } from "react";
import { useSearchParams } from "react-router";

export type SortDirection = "asc" | "desc";

export interface UseListQueryParamsOptions<F extends string> {
  filterKeys: readonly F[];
  sortableFields: readonly string[];
  defaultSortField: string;
  defaultSortDirection?: SortDirection;
  defaultPageSize?: number;
  allowedPageSizes?: readonly number[];
}

const DEFAULT_ALLOWED_PAGE_SIZES = [5, 10, 20, 50] as const;

export function useListQueryParams<F extends string>({
  filterKeys,
  sortableFields,
  defaultSortField,
  defaultSortDirection = "asc",
  defaultPageSize = 10,
  allowedPageSizes = DEFAULT_ALLOWED_PAGE_SIZES,
}: UseListQueryParamsOptions<F>) {
  const [searchParams, setSearchParams] = useSearchParams();

  const sortableSet = useMemo(() => new Set(sortableFields), [sortableFields]);
  const defaultSort = `${defaultSortField},${defaultSortDirection}`;

  const rawPage = Number(searchParams.get("page") ?? "1");
  const page = Number.isFinite(rawPage) && rawPage >= 1 ? Math.floor(rawPage) : 1;

  const rawSize = Number(searchParams.get("size") ?? String(defaultPageSize));
  const size = allowedPageSizes.includes(rawSize) ? rawSize : defaultPageSize;

  const rawSort = searchParams.get("sort");
  const { sortField, sortDirection } = useMemo(() => {
    if (!rawSort) {
      return { sortField: defaultSortField, sortDirection: defaultSortDirection };
    }
    const [rawField, rawDir] = rawSort.split(",");
    const field = sortableSet.has(rawField) ? rawField : defaultSortField;
    const direction: SortDirection =
      rawDir === "desc" ? "desc" : rawDir === "asc" ? "asc" : defaultSortDirection;
    return { sortField: field, sortDirection: direction };
  }, [defaultSortDirection, defaultSortField, rawSort, sortableSet]);

  const sort = `${sortField},${sortDirection}`;

  const filters = useMemo(() => {
    const result = {} as Record<F, string>;
    for (const key of filterKeys) {
      result[key] = searchParams.get(key) ?? "";
    }
    return result;
  }, [filterKeys, searchParams]);

  const writeParams = useCallback(
    (next: { filters: Record<F, string>; page: number; size: number; sort: string }) => {
      const params = new URLSearchParams();
      for (const key of filterKeys) {
        const value = next.filters[key]?.trim();
        if (value) {
          params.set(key, value);
        }
      }
      if (next.page > 1) {
        params.set("page", String(next.page));
      }
      if (next.size !== defaultPageSize) {
        params.set("size", String(next.size));
      }
      if (next.sort !== defaultSort) {
        params.set("sort", next.sort);
      }
      setSearchParams(params);
    },
    [defaultPageSize, defaultSort, filterKeys, setSearchParams],
  );

  const setPage = useCallback(
    (nextPage: number) => {
      const safePage = Number.isFinite(nextPage) && nextPage >= 1 ? Math.floor(nextPage) : 1;
      writeParams({ filters, page: safePage, size, sort });
    },
    [filters, size, sort, writeParams],
  );

  const setSize = useCallback(
    (nextSize: number) => {
      const safeSize = allowedPageSizes.includes(nextSize) ? nextSize : defaultPageSize;
      writeParams({ filters, page: 1, size: safeSize, sort });
    },
    [allowedPageSizes, defaultPageSize, filters, sort, writeParams],
  );

  const toggleSort = useCallback(
    (field: string) => {
      const targetField = sortableSet.has(field) ? field : defaultSortField;
      const nextDirection: SortDirection =
        sortField === targetField && sortDirection === "asc" ? "desc" : "asc";
      writeParams({ filters, page: 1, size, sort: `${targetField},${nextDirection}` });
    },
    [defaultSortField, filters, size, sortDirection, sortField, sortableSet, writeParams],
  );

  const setFilters = useCallback(
    (nextPartial: Partial<Record<F, string>>) => {
      const merged = { ...filters };
      for (const key of filterKeys) {
        if (key in nextPartial) {
          merged[key] = nextPartial[key] ?? "";
        }
      }
      writeParams({ filters: merged, page: 1, size, sort });
    },
    [filterKeys, filters, size, sort, writeParams],
  );

  const resetFilters = useCallback(() => {
    const empty = {} as Record<F, string>;
    for (const key of filterKeys) {
      empty[key] = "";
    }
    writeParams({ filters: empty, page: 1, size, sort });
  }, [filterKeys, size, sort, writeParams]);

  return {
    page,
    size,
    sortField,
    sortDirection,
    sort,
    filters,
    allowedPageSizes,
    setPage,
    setSize,
    toggleSort,
    setFilters,
    resetFilters,
  };
}
