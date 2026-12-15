import type AnalyseCtrl from '../../ctrl';
import type { Key as CgKey } from 'chessground/types';

// a sowing that ends in the player's own store is a lift, and the player sows again
export const configure = (ctrl: AnalyseCtrl): void => {
  ctrl.controlConfig.mutateCgOpts = (node: Tree.Node, config) => {
    const liftDests = (node.lifts?.match(/[a-f][1-2]/g) as CgKey[] | null) ?? [];
    config.liftable = { liftDests };
  };

  ctrl.controlConfig.cgHooks = {
    onUserLift: (dest: string) => {
      playstrategy.sound.play('move');
      ctrl.sendAnaLift(dest as CgKey);
    },
  };

  ctrl.controlConfig.needsDestsRefetch = (node: Tree.Node) => node.lifts == null;
};
