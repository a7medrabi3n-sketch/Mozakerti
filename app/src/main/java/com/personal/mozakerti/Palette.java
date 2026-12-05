package com.personal.mozakerti;

/** ألوان الوضع الداكن والفاتح */
final class Palette {
    boolean dark;
    int bg;
    int panel;
    int text;
    int muted;
    int accent;
    int onAccent;
    int secondary;
    int heroStart;
    int heroEnd;
    int heroSub;
    int logoBg;
    int overdue;

    private Palette() {
    }

    static Palette of(boolean dark) {
        Palette p = new Palette();
        p.dark = dark;
        if (dark) {
            p.bg = 0xFF0B1220;
            p.panel = 0xFF152238;
            p.text = 0xFFFFFFFF;
            p.muted = 0xFFA7B4C7;
            p.accent = 0xFF56D6A3;
            p.onAccent = 0xFF0B1220;
            p.secondary = 0xFF263B56;
            p.heroStart = 0xFF164B43;
            p.heroEnd = 0xFF1B2D48;
            p.heroSub = 0xFFD0DDE0;
            p.logoBg = 0xFF194B41;
            p.overdue = 0xFFFFB86B;
        } else {
            p.bg = 0xFFF3F6FA;
            p.panel = 0xFFFFFFFF;
            p.text = 0xFF0B1220;
            p.muted = 0xFF5B6B82;
            p.accent = 0xFF1F9D74;
            p.onAccent = 0xFFFFFFFF;
            p.secondary = 0xFFE2E9F2;
            p.heroStart = 0xFFCDEFE2;
            p.heroEnd = 0xFFDCE6F7;
            p.heroSub = 0xFF23364D;
            p.logoBg = 0xFFD3F2E6;
            p.overdue = 0xFFC05A00;
        }
        return p;
    }
}
