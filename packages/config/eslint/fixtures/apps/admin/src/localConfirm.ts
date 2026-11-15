export function askBeforeDelete(confirm: (message: string) => boolean): boolean {
  return confirm('Delete this saree?');
}
