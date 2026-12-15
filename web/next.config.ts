import type {NextConfig} from 'next';
import withFlowbiteReact from "flowbite-react/plugin/nextjs";

const nextConfig: NextConfig = {
  /* config options here */
  reactStrictMode: false,
  experimental: {
    agentUpgrade: 'security',
  },
};

export default withFlowbiteReact(nextConfig);