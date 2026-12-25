package going9.laptopgg.web.dto.request;

public class CommentDeleteRequest {
    private String passWord;

    public CommentDeleteRequest() {
    }

    public CommentDeleteRequest(String passWord) {
        this.passWord = passWord;
    }

    public String getPassWord() {
        return passWord;
    }

    public void setPassWord(String passWord) {
        this.passWord = passWord;
    }
}
