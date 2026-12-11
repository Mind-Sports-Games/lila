import { bindFavHighlight } from 'common/favourites';

playstrategy.load.then(() => {
  const toggle = document.querySelector<HTMLElement>('.fav-highlight'),
    page = toggle?.closest<HTMLElement>('main');
  if (toggle && page) bindFavHighlight(page, toggle);
});
