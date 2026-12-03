package com.dop.cinemaservice.controller;

import com.dop.cinemaservice.dto.CreateShowtimeRequest;
import com.dop.cinemaservice.dto.ShowtimeResponse;
import com.dop.cinemaservice.service.CatalogService;
import com.dop.cinemaservice.service.ShowtimeService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin endpoints. Not protected yet: the API gateway will restrict /api/admin/** later. */
@RestController
@RequestMapping("/api/admin/showtimes")
public class ShowtimeAdminController {

    private final ShowtimeService showtimeService;
    private final CatalogService catalogService;

    public ShowtimeAdminController(ShowtimeService showtimeService, CatalogService catalogService) {
        this.showtimeService = showtimeService;
        this.catalogService = catalogService;
    }

    @PostMapping
    public ResponseEntity<ShowtimeResponse> create(@Valid @RequestBody CreateShowtimeRequest request) {
        Long id = showtimeService.create(request).getId();
        return ResponseEntity
                .created(URI.create("/api/showtimes/" + id))
                .body(catalogService.getShowtime(id));
    }
}
