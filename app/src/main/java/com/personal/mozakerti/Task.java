package com.personal.mozakerti;

/** مهمة واحدة أو تسجيل صوتي */
public final class Task {
    public final long id;
    public final String title;
    public final String note;
    public final long due;      // 0 يعني مفيش موعد
    public final boolean done;
    public final String audio;  // مسار ملف الصوت، أو null

    public Task(long id, String title, String note, long due, boolean done, String audio) {
        this.id = id;
        this.title = title;
        this.note = note;
        this.due = due;
        this.done = done;
        this.audio = audio;
    }

    public boolean hasDue() {
        return due > 0;
    }

    public boolean hasAudio() {
        return audio != null && !audio.isEmpty();
    }
}
