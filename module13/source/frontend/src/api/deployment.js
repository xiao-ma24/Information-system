export const campusMode = import.meta.env?.MODE === 'campus';
const moduleBase = import.meta.env?.BASE_URL || '/';

export function moduleApiPath(path) {
  return campusMode && path?.startsWith('/api/') ? moduleBase + path.slice(1) : path;
}
