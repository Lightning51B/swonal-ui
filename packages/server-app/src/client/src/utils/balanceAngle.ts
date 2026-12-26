/** Map the Android symmetry meter’s 6–94% travel onto the inner dial arc. */
export function balanceAngle(signedBalance: number): number {
  const travel = Math.max(0, Math.abs(signedBalance) - 8) * 0.35;
  return Math.sign(signedBalance) * Math.min(44, travel) * (32 / 44);
}
