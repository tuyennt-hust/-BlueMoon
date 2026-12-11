import { getLoginTokenPayload } from "./index";

const token = (payload) =>
  `e30.${btoa(JSON.stringify(payload)).replace(/=/g, "")}.signature`;

const validClaims = () => {
  const now = Math.floor(Date.now() / 1000);
  return { sub: "alice", role: "ROLE_USER", iat: now - 10, exp: now + 3600 };
};

test("accepts a well-formed unexpired token with backend login claims", () => {
  expect(getLoginTokenPayload(token(validClaims()))).toMatchObject({
    sub: "alice",
    role: "ROLE_USER",
  });
});

test.each([
  ["missing token", null],
  ["malformed compact JWT", "not-a-jwt"],
  ["missing subject", token({ ...validClaims(), sub: " " })],
  ["missing issued-at claim", () => {
    const { iat, ...claims } = validClaims();
    return token(claims);
  }],
  ["missing expiration claim", () => {
    const { exp, ...claims } = validClaims();
    return token(claims);
  }],
  ["expired token", token({ ...validClaims(), exp: 1 })],
  ["missing role", () => {
    const { role, ...claims } = validClaims();
    return token(claims);
  }],
  ["unsupported role", token({ ...validClaims(), role: "ROLE_LEGACY_BILL_ONLY" })],
])("rejects %s", (_description, value) => {
  const supplied = typeof value === "function" ? value() : value;
  expect(getLoginTokenPayload(supplied)).toBeNull();
});
