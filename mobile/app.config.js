const config = require('./app.json').expo;
module.exports = () => {
  const profile = process.env.EAS_BUILD_PROFILE;
  if (profile === 'preview' || profile === 'production') {
    const url = process.env.EXPO_PUBLIC_API_URL ?? '';
    if (!/^https:\/\/[^/]+\/api\/v1\/?$/.test(url)) {
      throw new Error('Set HTTPS EXPO_PUBLIC_API_URL ending in /api/v1 in the selected EAS environment before building.');
    }
  }
  return config;
};
