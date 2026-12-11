package io.github.thesilver0913.xenon.render;

import java.util.ArrayList;
import java.util.Collection;

/** 消す物が空のときの removeAll で、一覧をたどらずに戻る ArrayList。それ以外は ArrayList と同じ。 */
@SuppressWarnings("rawtypes")
public final class SkipEmptyRemoveList extends ArrayList {

    private static final long serialVersionUID = 1L;

    @SuppressWarnings("unchecked")
    public SkipEmptyRemoveList(Collection c) {
        super(c);
    }

    @Override
    public boolean removeAll(Collection c) {
        if (c.isEmpty()) return false;
        return super.removeAll(c);
    }
}
