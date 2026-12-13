const test = require('node:test');
const assert = require('node:assert/strict');
const configuration = require('../app.config.js');
test('release configuration rejects missing and insecure API URLs', () => {
  const originalProfile = process.env.EAS_BUILD_PROFILE;
  const originalUrl = process.env.EXPO_PUBLIC_API_URL;
  try {
    process.env.EAS_BUILD_PROFILE = 'preview'; delete process.env.EXPO_PUBLIC_API_URL;
    assert.throws(configuration, /HTTPS/);
    process.env.EXPO_PUBLIC_API_URL = 'http://10.0.2.2:8080/api/v1'; assert.throws(configuration, /HTTPS/);
    process.env.EAS_BUILD_PROFILE = 'production';
    process.env.EXPO_PUBLIC_API_URL = 'https://api.example.com/api/v1';
    assert.equal(configuration().android.package, 'com.orbit.adhd');
    assert.equal(configuration().scheme, 'orbitadhd');
  } finally {
    if (originalProfile === undefined) delete process.env.EAS_BUILD_PROFILE; else process.env.EAS_BUILD_PROFILE = originalProfile;
    if (originalUrl === undefined) delete process.env.EXPO_PUBLIC_API_URL; else process.env.EXPO_PUBLIC_API_URL = originalUrl;
  }
});
