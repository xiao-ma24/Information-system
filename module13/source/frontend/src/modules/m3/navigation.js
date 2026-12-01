const caseServices = new Set(['scholarship', 'stipend', 'honors']);

// 仅合并已通过 visibleNavigation 权限过滤的菜单展示，原业务路由与授权仍分别保留。
export function awardMenuServices(services = []) {
  const cases = services.filter((service) => caseServices.has(service.id));
  if (!cases.length) return services;
  let inserted = false;
  return services.flatMap((service) => {
    if (!caseServices.has(service.id)) return [service];
    if (inserted) return [];
    inserted = true;
    return [
      {
        ...cases[0],
        label: '奖助与评优综合办理',
        navigationQuery: { view: 'all' },
        activeServiceIds: cases.map((item) => item.id),
      },
    ];
  });
}

export function isServiceActive(service, id) {
  return service.activeServiceIds?.includes(id) ?? service.id === id;
}
