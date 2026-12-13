import { act, renderHook } from '@testing-library/react';
import { useAuthRequest } from './useAuthRequest';

test('allows only one in-flight submission', async () => {
  const { result } = renderHook(() => useAuthRequest());
  const submit = jest.fn(async () => {});
  await act(async () => {
    await Promise.all([result.current.run(submit), result.current.run(submit)]);
  });
  expect(submit).toHaveBeenCalledTimes(1);
  expect(result.current.isBlocked).toBe(false);
});

test.each([
  ['5', 5],
  ['Sat, 31 Jan 2026 12:00:05 GMT', 5],
  [null, 300],
])('honors Retry-After %s and releases the cooldown', (header, seconds) => {
  jest.useFakeTimers();
  jest.setSystemTime(new Date('2026-01-31T12:00:00Z'));
  try {
    const { result } = renderHook(() => useAuthRequest(300));
    act(() => result.current.handleRateLimit({ status: 429, headers: { get: () => header } }));
    expect(result.current.isBlocked).toBe(true);
    expect(result.current.rateLimitMessage).toContain(`${seconds} giây`);
    act(() => jest.advanceTimersByTime(seconds * 1000));
    expect(result.current.isBlocked).toBe(false);
  } finally {
    jest.useRealTimers();
  }
});
