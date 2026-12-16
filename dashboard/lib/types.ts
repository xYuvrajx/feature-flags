export type User = {
  id: number;
  email: string;
};

export type Project = {
  id: number;
  name: string;
};

export type Environment = "DEV" | "PROD";

export const ENVIRONMENTS: Environment[] = ["DEV", "PROD"];

export type Rule = {
  users?: string[];
  attribute?: string;
  operator?: "IN" | "NOT_IN";
  values?: string[];
  percent?: number;
};

export type ApiKey = {
  id: number;
  name: string;
  environment: Environment;
  createdAt: string;
  revokedAt: string | null;
};

export type CreatedApiKey = {
  id: number;
  name: string;
  environment: Environment;
  key: string;
};

export type Flag = {
  id: number;
  key: string;
  description: string | null;
  enabled: Record<Environment, boolean>;
  rules: Record<Environment, Rule[]>;
};
