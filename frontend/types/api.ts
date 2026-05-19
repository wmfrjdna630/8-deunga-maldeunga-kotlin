export interface ApiResponse<T> {
  code: string;
  message: string;
  result: T;
}

export interface PageResponse<T> {
  content: T[];
  page: number; // 0-indexed
  size: number;
  numberOfElements: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
  hasNext: boolean;
  hasPrevious: boolean;
}

export type Page<T> = PageResponse<T>;

export class ApiError extends Error {
  constructor(
    public readonly code: string,
    message: string,
    public readonly status: number,
  ) {
    super(message);
    this.name = "ApiError";
  }
}
