package going9.laptopgg.web.dto.request;

public class CommentUpdateRequest {
    private String passWord;
    private String content;

    public CommentUpdateRequest() {
    }

    public CommentUpdateRequest(String passWord, String content) {
        this.passWord = passWord;
        this.content = content;
    }

    public String getPassWord() {
        return passWord;
    }

    public void setPassWord(String passWord) {
        this.passWord = passWord;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
