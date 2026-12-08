import { canUseBoardEditor } from 'common/editor';
import { setFavourites } from 'common/favourites';
import * as xhr from 'common/xhr';

playstrategy.load.then(() => {
  $('#library-section').each(function (this: HTMLElement) {
    const $editorLink = $('.library-links .library-editor');
    const $rulesLink = $('.library-links .library-rules');
    const variant = extractVariantKey($rulesLink);
    if (variant && !canUseBoardEditor(variant)) {
      $editorLink.remove();
    }
  });

  document.querySelectorAll<HTMLButtonElement>('button.library-fav[data-url]').forEach(bindFav);

  function extractVariantKey($rulesLink: Cash): VariantKey | undefined {
    if ($rulesLink.length) {
      const href = $rulesLink.attr('href') || '';
      const parts = href.split('/');
      return parts[parts.length - 1] as VariantKey;
    }
    return undefined;
  }
});

// the count carries the other number and its title in data-alt and data-alt-title, so a toggle swaps them
function bindFav(button: HTMLButtonElement) {
  const count = button.querySelector<HTMLElement>('.library-fav__count');
  const label = button.querySelector<HTMLElement>('.library-fav__label');
  const render = (on: boolean) => {
    button.setAttribute('aria-pressed', String(on));
    button.querySelector('.fav-star')?.classList.toggle('on', on);
    if (label) label.textContent = (on ? button.dataset.on : button.dataset.off) || '';
    if (count) {
      [count.textContent, count.dataset.alt] = [count.dataset.alt || '', count.textContent || ''];
      [count.title, count.dataset.altTitle] = [count.dataset.altTitle || '', count.title];
    }
  };
  button.addEventListener('click', () => {
    const on = button.getAttribute('aria-pressed') !== 'true';
    render(on);
    button.disabled = true;
    xhr
      .json(xhr.url(button.dataset.url!, { v: on ? 1 : 0 }), { method: 'post' })
      .then(
        (res: { favourites: string[] }) => setFavourites(new Set(res.favourites)),
        () => render(!on),
      )
      .finally(() => (button.disabled = false));
  });
}
