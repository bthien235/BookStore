package fit.hutech.giuaky_buithanhthien_3028.repositories;

import fit.hutech.giuaky_buithanhthien_3028.entities.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ICategoryRepository extends
        JpaRepository<Category, Long> {
}
