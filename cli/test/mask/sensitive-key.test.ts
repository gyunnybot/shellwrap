import { describe, it, expect } from 'vitest';
import { isSensitiveKeyName, _splitKeyName } from '../../src/mask/sensitive-key.js';

describe('splitKeyName', () => {
  it('should split by underscore', () => {
    expect(_splitKeyName('API_KEY')).toEqual(['api', 'key']);
    expect(_splitKeyName('DB_PASSWORD')).toEqual(['db', 'password']);
  });

  it('should split by dot', () => {
    expect(_splitKeyName('client.secret')).toEqual(['client', 'secret']);
    expect(_splitKeyName('db.password')).toEqual(['db', 'password']);
  });

  it('should split by hyphen', () => {
    expect(_splitKeyName('api-key')).toEqual(['api', 'key']);
    expect(_splitKeyName('client-secret')).toEqual(['client', 'secret']);
  });

  it('should split camelCase', () => {
    expect(_splitKeyName('dbPassword')).toEqual(['db', 'password']);
    expect(_splitKeyName('apiKey')).toEqual(['api', 'key']);
    expect(_splitKeyName('clientSecret')).toEqual(['client', 'secret']);
  });

  it('should handle mixed separators', () => {
    expect(_splitKeyName('API_keyValue')).toEqual(['api', 'key', 'value']);
    expect(_splitKeyName('db.passwordHash')).toEqual(['db', 'password', 'hash']);
  });

  it('should handle all caps', () => {
    expect(_splitKeyName('APIKEY')).toEqual(['apikey']); // all caps stays together
    expect(_splitKeyName('API_KEY')).toEqual(['api', 'key']);
    expect(_splitKeyName('HTTPClient')).toEqual(['http', 'client']);
  });
});

describe('isSensitiveKeyName', () => {
  describe('should return true for sensitive keys', () => {
    const sensitiveKeys = [
      'API_KEY',
      'api_key',
      'apiKey',
      'api-key',
      'OPENAI_API_KEY',
      'DB_PASSWORD',
      'password',
      'PASSWORD',
      'dbPassword',
      'PASSWD',
      'userPasswd',
      'SECRET_KEY',
      'client_secret',
      'clientSecret',
      'AUTH_TOKEN',
      'authToken',
      'JWT_TOKEN',
      'access_token',
      'CREDENTIAL',
      'aws_credentials',
      'API_SECRET',
      'pass', // exact word
    ];

    for (const key of sensitiveKeys) {
      it(`"${key}" should be sensitive`, () => {
        expect(isSensitiveKeyName(key)).toBe(true);
      });
    }
  });

  describe('should return false for non-sensitive keys', () => {
    const nonSensitiveKeys = [
      'KEYBOARD', // KEY is part of word
      'keyboard',
      'MONKEY', // KEY is part of word
      'bypass_flag', // pass is part of word
      'bypass',
      'USER_NAME',
      'DATABASE_URL',
      'PORT',
      'HOST',
      'GIT_AUTHOR_NAME',
      'PATH',
      'passenger', // pass is part of word
      'compass', // pass is part of word
      'keystone', // key is part of word
    ];

    for (const key of nonSensitiveKeys) {
      it(`"${key}" should not be sensitive`, () => {
        expect(isSensitiveKeyName(key)).toBe(false);
      });
    }
  });
});
