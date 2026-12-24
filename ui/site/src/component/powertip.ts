import * as xhr from 'common/xhr';
import { requestIdleCallback } from './functions';

const inCrosstable = (el: HTMLElement) => document.querySelector('.crosstable')?.contains(el);

function onPowertipPreRender(id: string) {
  return function (el: HTMLAnchorElement & { hasActiveHover?: boolean }) {
    const url = ($(el).data('href') || el.href).replace(/\?.+$/, '');
    const tipEl = document.getElementById(id) as HTMLElement;
    // revealed once the content is in and placed for its real size
    tipEl.style.visibility = 'hidden';
    xhr.text(url + '/mini').then(html => {
      // set by the powertip plugin; false once the tip closed or moved on to another element
      if (!el.hasActiveHover) return;
      tipEl.innerHTML = html;
      playstrategy.contentLoaded(tipEl);
      $.powerTip.reposition($(el));
      tipEl.style.visibility = '';
    });
  };
}

const userPowertip = (el: HTMLElement, pos?: PowerTip.Placement) => {
  pos = pos || (el.getAttribute('data-pt-pos') as PowerTip.Placement) || (inCrosstable(el) ? 'n' : 's');
  $(el)
    .removeClass('ulpt')
    .powerTip({
      preRender: onPowertipPreRender('powerTip'),
      placement: pos,
    });
};

function gamePowertip(el: HTMLElement) {
  $(el)
    .removeClass('glpt')
    .powerTip({
      preRender: onPowertipPreRender('miniGame'),
      placement: inCrosstable(el) ? 'n' : 'w',
      popupId: 'miniGame',
    });
}

function powerTipWith(el: HTMLElement, ev: Event, f: (el: HTMLElement) => void) {
  if (!('ontouchstart' in window)) {
    f(el);
    $.powerTip.show(el, ev);
  }
}

function onIdleForAll(par: HTMLElement, sel: string, f: (el: HTMLElement) => void) {
  requestIdleCallback(
    () => Array.prototype.forEach.call(par.querySelectorAll(sel), (el: HTMLElement) => f(el)), // do not codegolf to `f`
    800,
  );
}

const powertip = {
  watchMouse() {
    document.body.addEventListener('mouseover', e => {
      const t = e.target as HTMLElement,
        cl = t.classList;
      if (cl.contains('ulpt')) powerTipWith(t, e, userPowertip);
      else if (cl.contains('glpt')) powerTipWith(t, e, gamePowertip);
    });
  },
  manualGameIn(parent: HTMLElement) {
    onIdleForAll(parent, '.glpt', gamePowertip);
  },
  manualGame: gamePowertip,
  manualUser: userPowertip,
  manualUserIn(parent: HTMLElement) {
    onIdleForAll(parent, '.ulpt', userPowertip);
  },
};

export default powertip;
