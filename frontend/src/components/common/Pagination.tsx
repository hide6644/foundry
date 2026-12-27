import { useTranslation } from "react-i18next";
import { cn } from "../../lib/utils";
import { Button } from "../ui/Button";

export interface PaginationProps {
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  onPageChange: (nextPage: number) => void;
}

const DEFAULT_RANGE_SIZE = 2;

export function Pagination({
  page,
  size,
  totalElements,
  totalPages,
  onPageChange,
}: PaginationProps) {
  const { t } = useTranslation();

  const summary =
    totalElements === 0
      ? t("paging.noItemsFound")
      : totalPages <= 1
        ? t("paging.allItemsFound", { total: totalElements })
        : t("paging.someItemsFound", {
            total: totalElements,
            from: (page - 1) * size + 1,
            to: Math.min(page * size, totalElements),
          });

  const pages = buildPageWindow(page, totalPages, DEFAULT_RANGE_SIZE);
  const hasPrev = page > 1;
  const hasNext = page < totalPages;

  return (
    <div className="flex flex-col items-start justify-between gap-3 sm:flex-row sm:items-center">
      <p className="text-sm text-slate-600">{summary}</p>
      {totalPages > 0 && (
        <nav aria-label="Pagination" className="flex flex-wrap items-center gap-1">
          <Button
            variant="outline"
            size="sm"
            disabled={!hasPrev}
            onClick={() => onPageChange(1)}
          >
            {t("button.first")}
          </Button>
          <Button
            variant="outline"
            size="sm"
            disabled={!hasPrev}
            onClick={() => onPageChange(page - 1)}
          >
            {t("button.previous")}
          </Button>
          {pages.map((num) => (
            <Button
              key={num}
              variant={num === page ? "primary" : "outline"}
              size="sm"
              aria-current={num === page ? "page" : undefined}
              className={cn("min-w-8", num === page && "pointer-events-none")}
              onClick={() => onPageChange(num)}
            >
              {num}
            </Button>
          ))}
          <Button
            variant="outline"
            size="sm"
            disabled={!hasNext}
            onClick={() => onPageChange(page + 1)}
          >
            {t("button.next")}
          </Button>
          <Button
            variant="outline"
            size="sm"
            disabled={!hasNext}
            onClick={() => onPageChange(totalPages)}
          >
            {t("button.last")}
          </Button>
        </nav>
      )}
    </div>
  );
}

function buildPageWindow(
  current: number,
  totalPages: number,
  rangeSize: number,
): number[] {
  if (totalPages <= 0) {
    return [];
  }
  const windowSize = rangeSize * 2 + 1;
  let start = Math.max(1, current - rangeSize);
  const end = Math.min(totalPages, start + windowSize - 1);
  start = Math.max(1, end - windowSize + 1);

  const result: number[] = [];
  for (let p = start; p <= end; p++) {
    result.push(p);
  }
  return result;
}
