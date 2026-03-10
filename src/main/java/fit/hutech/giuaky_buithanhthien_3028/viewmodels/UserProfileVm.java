package fit.hutech.giuaky_buithanhthien_3028.viewmodels;

import fit.hutech.giuaky_buithanhthien_3028.constants.Provider;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class UserProfileVm {
    private String username;
    private String email;
    private String phone;
    private boolean oauthAccount;

    public static UserProfileVm from(User user) {
        String provider = user.getProvider() == null ? "" : user.getProvider().trim();
        return UserProfileVm.builder()
                .username(user.getUsername())
                .email(user.getEmail())
                .phone(user.getPhone())
                .oauthAccount(Provider.GOOGLE.value.equalsIgnoreCase(provider))
                .build();
    }
}
