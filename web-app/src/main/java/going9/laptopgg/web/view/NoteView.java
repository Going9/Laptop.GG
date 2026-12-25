package going9.laptopgg.web.view;

import going9.laptopgg.recommendation.Note;

public record NoteView(String code, String text) {
    public static NoteView from(Note note) {
        return new NoteView(note.code(), note.text());
    }
}
