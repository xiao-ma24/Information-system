const base = import.meta.env.BASE_URL

export const clinicHref = (path) => base.slice(0, -1) + path
export const localHref = (path) => path.startsWith(base) ? path.slice(base.length - 1) : path
