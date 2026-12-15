import nextJest from 'next/jest.js';

// next/jest compiles tests with SWC and mocks CSS, images and next/font.
const createJestConfig = nextJest({dir: './'});

// Packages in node_modules that must be compiled too: flowbite-react's
// CommonJS build requires debounce, which is published only as an ES module.
const ESM_ONLY_PACKAGES = ['debounce'];

const createConfig = createJestConfig({
  testEnvironment: 'jsdom',
  // so each test's expectations only see its own calls to shared mocks
  clearMocks: true,
  setupFilesAfterEnv: ['<rootDir>/jest.setup.ts'],
});

export default async function config() {
  const jestConfig = await createConfig();
  return {
    ...jestConfig,
    // next/jest only lets custom config add patterns, so add the packages to
    // the exceptions in its node_modules pattern instead.
    transformIgnorePatterns: jestConfig.transformIgnorePatterns.map(
      (pattern) =>
        pattern.startsWith('/node_modules/(?!.pnpm)(?!(')
          ? pattern.replace('(?!(', `(?!(${ESM_ONLY_PACKAGES.join('|')}|`)
          : pattern,
    ),
  };
}
