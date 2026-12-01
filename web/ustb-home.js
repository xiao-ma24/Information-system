/* News and links stay in index.html: the homepage works without JavaScript. */
(() => {
  const menuButton = document.querySelector('.ustb-menu-toggle');
  const navigation = document.querySelector('#ustb-main-nav');
  const submenuButtons = document.querySelectorAll('.ustb-submenu-toggle');
  const mobile = window.matchMedia('(max-width: 996px)');
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');

  function closeSubmenus() {
    submenuButtons.forEach(button => {
      button.setAttribute('aria-expanded', 'false');
      button.closest('.ustb-nav-item').classList.remove('is-open');
    });
  }

  function closeMenu() {
    menuButton.setAttribute('aria-expanded', 'false');
    navigation.classList.remove('is-open');
    closeSubmenus();
  }

  menuButton.addEventListener('click', () => {
    const open = menuButton.getAttribute('aria-expanded') !== 'true';
    menuButton.setAttribute('aria-expanded', String(open));
    navigation.classList.toggle('is-open', open);
    if (!open) closeSubmenus();
  });

  submenuButtons.forEach(button => {
    button.addEventListener('click', () => {
      const open = button.getAttribute('aria-expanded') !== 'true';
      closeSubmenus();
      button.setAttribute('aria-expanded', String(open));
      button.closest('.ustb-nav-item').classList.toggle('is-open', open);
    });
  });

  document.addEventListener('keydown', event => {
    if (event.key !== 'Escape') return;
    const hadFocus = navigation.contains(document.activeElement);
    closeMenu();
    if (hadFocus) {
      if (mobile.matches) menuButton.focus();
      else document.activeElement.blur();
    }
  });
  document.addEventListener('click', event => {
    if (mobile.matches && !event.target.closest('.ustb-header')) closeMenu();
  });

  const quickPanel = document.querySelector('#ustb-quick-panel');
  const collapse = document.querySelector('.ustb-quick-collapse');
  const expand = document.querySelector('.ustb-quick-expand');
  function setQuickNav(open, focus = false) {
    quickPanel.hidden = !open;
    expand.hidden = open;
    collapse.setAttribute('aria-expanded', String(open));
    expand.setAttribute('aria-expanded', String(open));
    if (focus) (open ? collapse : expand).focus();
  }
  collapse.addEventListener('click', () => setQuickNav(false, true));
  expand.addEventListener('click', () => setQuickNav(true, true));
  mobile.addEventListener('change', () => {
    closeMenu();
    // The phone layout always shows its compact bottom service bar.
    setQuickNav(true);
  });

  document.querySelector('#ustb-back-to-top').addEventListener('click', event => {
    event.preventDefault();
    window.scrollTo({ top: 0, behavior: reducedMotion.matches ? 'instant' : 'smooth' });
  });

  document.querySelector('#ustb-search').addEventListener('submit', event => {
    event.preventDefault();
    const input = document.querySelector('#ustb-search-query');
    const query = input.value.trim();
    if (!query) {
      input.focus();
      return;
    }
    window.open(`https://aisearch.ustb.edu.cn/#/index?searchWord=${encodeURIComponent(query)}`,
      '_blank', 'noopener,noreferrer');
  });
})();
