import type { NextConfig } from 'next';

const nextConfig: NextConfig = {
  reactStrictMode: true,
  // Repo guidance lives in CLAUDE.md; don't let `next dev` write its own AGENTS.md.
  agentRules: false,
  // packages/ui ships TypeScript source.
  transpilePackages: ['@sakhi/ui'],
};

export default nextConfig;
