import nextJest from 'next/jest.js';

// next/jest compiles tests with SWC and mocks CSS, images and next/font.
const createJestConfig = nextJest({dir: './'});

export default createJestConfig({
  testEnvironment: 'jsdom',
  setupFilesAfterEnv: ['<rootDir>/jest.setup.ts'],
});
