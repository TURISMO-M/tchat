import firebaseRulesPlugin from '@firebase/eslint-plugin-security-rules';

export default [
  {
    ignores: ['dist/**/*', 'app/**/*', 'node_modules/**/*', '.git/**/*'],
  },
  firebaseRulesPlugin.configs['flat/recommended'],
];
