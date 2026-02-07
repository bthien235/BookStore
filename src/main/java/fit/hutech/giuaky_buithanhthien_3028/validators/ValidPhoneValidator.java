package fit.hutech.giuaky_buithanhthien_3028.validators;

import fit.hutech.giuaky_buithanhthien_3028.repositories.IUserRepository;
import fit.hutech.giuaky_buithanhthien_3028.validators.annotations.ValidPhone;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ValidPhoneValidator implements
        ConstraintValidator<ValidPhone, String> {
    
    @Autowired
    private IUserRepository userRepository;

    @Override
    public boolean isValid(String phone, ConstraintValidatorContext context) {
        if (userRepository == null || phone == null || phone.isEmpty()) {
            return true;
        }
        return !userRepository.existsByPhone(phone);
    }
}
