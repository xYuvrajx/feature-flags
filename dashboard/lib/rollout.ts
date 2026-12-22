// The same sum flag-client does in RuleEvaluator: CRC32(flagKey + ":" + userId) % 100.
// A user's bucket never changes, so raising the percentage only ever adds users.
export function bucket(flagKey: string, userId: string) {
  return crc32(`${flagKey}:${userId}`) % 100;
}

function crc32(text: string) {
  let crc = 0xffffffff;
  for (const byte of new TextEncoder().encode(text)) {
    crc ^= byte;
    for (let bit = 0; bit < 8; bit++) crc = crc & 1 ? (crc >>> 1) ^ 0xedb88320 : crc >>> 1;
  }
  return (crc ^ 0xffffffff) >>> 0;
}
