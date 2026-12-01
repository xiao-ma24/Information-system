export function visibleNavigation(navigation, user) {
  const granted = new Map((user?.menus ?? []).map((menu) => [menu.name, menu.services]));
  return navigation.filter((item) => granted.has(item.name)).map((item) => ({
    ...item,
    ...(item.services ? { services: item.services.filter((service) => granted.get(item.name).includes(service.id))
      .map(service => ({ ...service, label: service.roleLabels?.[user?.role] ?? service.label })) } : {}),
  }));
}

export function canVisit(navigation, user, route) {
  const known = navigation.find((item) => item.name === route.name);
  if (!known) return true; // 未知地址交由404页面处理。
  const menu = visibleNavigation(navigation, user).find((item) => item.name === route.name);
  if (!menu) return false;
  const service = route.params?.service;
  return !service || !known.services?.some((item) => item.id === service)
    || menu.services?.some((item) => item.id === service);
}

export function safeReturnPath(value) {
  if (typeof value !== 'string' || !value.startsWith('/') || value.startsWith('//')
      || /[\\\u0000-\u0020]/.test(value)) return '/';
  const url = new URL(value, 'https://local.invalid');
  return url.origin === 'https://local.invalid' && url.pathname !== '/login' ? value : '/';
}
