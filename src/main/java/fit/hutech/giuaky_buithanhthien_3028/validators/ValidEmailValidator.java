package fit.hutech.giuaky_buithanhthien_3028.validators;

import fit.hutech.giuaky_buithanhthien_3028.repositories.IUserRepository;
import fit.hutech.giuaky_buithanhthien_3028.validators.annotations.ValidEmail;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ValidEmailValidator implements
        ConstraintValidator<ValidEmail, String> {
    
    @Autowired
    private IUserRepository userRepository;

    @Override
    public boolean isValid(String email, ConstraintValidatorContext context) {
        if (userRepository == null || email == null || email.isEmpty()) {
            return true;
        }
        return !userRepository.existsByEmail(email);
    }
}
