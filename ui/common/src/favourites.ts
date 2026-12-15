export const favourites = (): Set<string> => new Set((document.body.dataset.fav || '').split(' ').filter(k => k));

export const setFavourites = (favs: Set<string>): void => {
  if (favs.size) document.body.dataset.fav = [...favs].sort().join(' ');
  else delete document.body.dataset.fav;
};

export const favMark = (keys: string[], favs: Set<string>): Record<string, boolean> => {
  const nb = keys.filter(k => favs.has(k)).length;
  return { fav: nb > 0, 'fav-some': nb > 0 && nb < keys.length };
};

interface TournamentGames {
  variant: { key: string };
  medleyVariantKeys?: string[];
}

const tournamentGames = (tour: TournamentGames): string[] => tour.medleyVariantKeys || [tour.variant.key];

export const isFavTournament = (tour: TournamentGames, favs: Set<string>): boolean =>
  tournamentGames(tour).some(k => favs.has(k));

export const favTournamentMark = (tour: TournamentGames, favs: Set<string>): Record<string, boolean> =>
  favMark(tournamentGames(tour), favs);

export const bindFavHighlight = (page: HTMLElement, toggle: HTMLElement): void =>
  toggle.addEventListener('click', () => {
    const on = toggle.getAttribute('aria-pressed') !== 'true';
    page.classList.toggle('fav-only', on);
    toggle.setAttribute('aria-pressed', String(on));
    toggle.querySelector('.fav-star')?.classList.toggle('on', on);
  });
