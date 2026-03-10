package fit.hutech.giuaky_buithanhthien_3028.viewmodels;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResetPasswordVm {
    private String token;
    private String newPassword;
    private String confirmPassword;
}
