const panels = Array.from(document.querySelectorAll('.overview-panel'));
const sectionLinks = document.querySelectorAll('.section-nav a');
const layout = document.querySelector('.overview-layout');
const overviewCrumbLabel = document.querySelector('#overview-crumb-label');
const overviewCrumbLink = document.querySelector('#overview-crumb-link');
const detailCrumb = document.querySelector('#detail-crumb');
const detailCrumbLabel = detailCrumb.firstElementChild;
const sectionMenuLabel = document.querySelector('#section-menu-label');
const closeSectionMenu = setupSectionMenu();
let activePanel;

const gallery = document.querySelector('.gallery');
const photos = Array.from(gallery.querySelectorAll('a'));
const photoDialog = document.querySelector('#photo-dialog');
const preview = document.querySelector('#photo-preview');
const caption = document.querySelector('#photo-caption');
const photoCount = document.querySelector('#photo-count');
let photoIndex = 0;
let photoTrigger;

function setupSectionMenu() {
  const toggle = document.querySelector('.section-menu-toggle');
  const menu = document.getElementById(toggle.getAttribute('aria-controls'));
  const compact = matchMedia('(max-width: 760px)');

  function setExpanded(expanded) {
    toggle.setAttribute('aria-expanded', String(expanded));
    menu.hidden = !expanded;
  }

  function close() {
    if (!compact.matches || menu.hidden) return;
    const restoreFocus = menu.contains(document.activeElement);
    setExpanded(false);
    if (restoreFocus) toggle.focus({ preventScroll: true });
  }

  function syncLayout() {
    const restoreFocus = compact.matches && menu.contains(document.activeElement);
    toggle.hidden = !compact.matches;
    setExpanded(!compact.matches);
    if (restoreFocus) toggle.focus({ preventScroll: true });
  }

  toggle.addEventListener('click', () => setExpanded(menu.hidden));
  menu.addEventListener('click', (event) => {
    if (event.target.closest('a')) close();
  });
  toggle.parentElement.addEventListener('keydown', (event) => {
    if (event.key !== 'Escape' || !compact.matches || menu.hidden) return;
    event.preventDefault();
    close();
  });
  compact.addEventListener('change', syncLayout);
  syncLayout();
  return close;
}

function showSection(moveFocus) {
  const fragment = location.hash.slice(1);
  const panel = panels.find((item) => item.id === fragment) || panels[0];
  if (panel === activePanel) return;

  activePanel = panel;
  if (photoDialog.open) photoDialog.close();

  const heading = panel.querySelector('h2');
  const title = heading.textContent.trim();
  const isOverview = panel === panels[0];

  for (const item of panels) item.hidden = item !== panel;
  for (const link of sectionLinks) {
    if (link.hash === '#' + panel.id) link.setAttribute('aria-current', 'page');
    else link.removeAttribute('aria-current');
  }

  overviewCrumbLabel.hidden = !isOverview;
  overviewCrumbLink.hidden = isOverview;
  detailCrumb.hidden = isOverview;
  overviewCrumbLabel.setAttribute('aria-current', isOverview ? 'page' : 'false');
  detailCrumbLabel.setAttribute('aria-current', isOverview ? 'false' : 'page');
  detailCrumbLabel.textContent = title;
  sectionMenuLabel.textContent = isOverview ? '学校概况' : title;
  document.title = `${isOverview ? '学校概况' : title} | 北京科技大学`;

  if (moveFocus) {
    closeSectionMenu();
    heading.focus({ preventScroll: true });
    layout.scrollIntoView({ block: 'start' });
  }
}

function showPhoto(index) {
  photoIndex = (index + photos.length) % photos.length;
  const photo = photos[photoIndex];
  const title = photo.textContent.trim();
  preview.src = photo.href;
  preview.alt = title;
  caption.textContent = title;
  photoCount.textContent = `${photoIndex + 1} / ${photos.length}`;
}

document.querySelector('.skip-link').addEventListener('click', (event) => {
  event.preventDefault();
  const content = document.querySelector('#overview-content');
  content.focus({ preventScroll: true });
  content.scrollIntoView({ block: 'start' });
});

gallery.addEventListener('click', (event) => {
  const photo = event.target.closest('a');
  if (!photo || event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
  if (typeof photoDialog.showModal !== 'function') return;

  event.preventDefault();
  photoTrigger = photo;
  showPhoto(photos.indexOf(photo));
  photoDialog.showModal();
});

document.querySelector('#previous-photo').addEventListener('click', () => showPhoto(photoIndex - 1));
document.querySelector('#next-photo').addEventListener('click', () => showPhoto(photoIndex + 1));

photoDialog.addEventListener('keydown', (event) => {
  if (event.altKey || event.ctrlKey || event.metaKey) return;
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return;
  event.preventDefault();
  showPhoto(photoIndex + (event.key === 'ArrowLeft' ? -1 : 1));
});

photoDialog.addEventListener('click', (event) => {
  if (event.target === photoDialog) photoDialog.close();
});

photoDialog.addEventListener('close', () => {
  photoTrigger?.focus();
});

window.addEventListener('hashchange', () => showSection(true));
showSection(false);
