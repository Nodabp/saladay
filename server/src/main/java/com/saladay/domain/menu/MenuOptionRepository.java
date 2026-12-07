package com.saladay.domain.menu;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MenuOptionRepository extends JpaRepository<MenuOption, Long> {

    List<MenuOption> findByMenuIdOrderByDisplayOrderAscIdAsc(Long menuId);
}
