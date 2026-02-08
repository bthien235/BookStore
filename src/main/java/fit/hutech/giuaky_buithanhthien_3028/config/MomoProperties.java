package fit.hutech.giuaky_buithanhthien_3028.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "momo")
public class MomoProperties {
    private String partnerCode;
    private String returnUrl;
    private String endPoint;
    private String ipnUrl;
    private String accessKey;
    private String secretKey;
    private String requestType;
}
