const form = document.querySelector('#campus-search');
const input = form.elements.namedItem('searchWord');

form.addEventListener('submit', (event) => {
  event.preventDefault();

  const query = input.value.trim();
  if (!query) {
    input.focus();
    return;
  }

  const url = 'https://aisearch.ustb.edu.cn/#/index?searchWord=' + encodeURIComponent(query);
  window.open(url, '_blank', 'noopener,noreferrer');
});
