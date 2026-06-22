module.exports = {
  root: true,
  env: { browser: true, es2021: true, node: true },
  extends: ['eslint:recommended', 'plugin:react/recommended', 'plugin:react-hooks/recommended'],
  parserOptions: { ecmaVersion: 'latest', sourceType: 'module', ecmaFeatures: { jsx: true } },
  settings: { react: { version: '18.3' } },
  rules: {
    'react/react-in-jsx-scope': 'off', // not needed with the new JSX transform
    'react/prop-types': 'off', // intentionally skipping prop-types in favor of JSDoc/usage clarity for this project size
  },
};
