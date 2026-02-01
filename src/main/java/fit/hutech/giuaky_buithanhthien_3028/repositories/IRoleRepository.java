package fit.hutech.giuaky_buithanhthien_3028.repositories;

import fit.hutech.giuaky_buithanhthien_3028.entities.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IRoleRepository extends JpaRepository<Role, Long> {
    Role findRoleById(Long id);
}