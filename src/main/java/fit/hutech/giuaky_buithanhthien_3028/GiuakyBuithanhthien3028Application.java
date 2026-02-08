package fit.hutech.giuaky_buithanhthien_3028;

import fit.hutech.giuaky_buithanhthien_3028.config.MomoProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
@EnableConfigurationProperties(MomoProperties.class)
public class GiuakyBuithanhthien3028Application {

	public static void main(String[] args) {
		SpringApplication.run(GiuakyBuithanhthien3028Application.class, args);
	}

}
