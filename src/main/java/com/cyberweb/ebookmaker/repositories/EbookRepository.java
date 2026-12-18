package com.cyberweb.ebookmaker.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cyberweb.ebookmaker.models.Ebook;
import com.cyberweb.ebookmaker.models.User;

public interface EbookRepository extends JpaRepository<Ebook, Long> {
    List<Ebook> findByUser(User user);
}
