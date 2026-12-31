package dev.stockpilot;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api")
@SecurityRequirement(name = "bearer")
class InventoryController {
    private final InventoryService inventory;
    private final Advisor advisor;

    InventoryController(InventoryService inventory, Advisor advisor) {
        this.inventory = inventory;
        this.advisor = advisor;
    }

    @GetMapping("/dashboard")
    InventoryService.Dashboard dashboard(@RequestParam(defaultValue = "7") int horizon) {
        return inventory.dashboard(horizon);
    }

    @GetMapping("/products/{id}")
    InventoryService.Product product(
            @PathVariable long id, @RequestParam(defaultValue = "7") int horizon) {
        return inventory.find(id, horizon);
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Long> create(@Valid @RequestBody InventoryService.NewProduct product) {
        return Map.of("id", inventory.create(product));
    }

    @PutMapping("/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void edit(@PathVariable long id, @Valid @RequestBody InventoryService.Edit edit) {
        inventory.update(id, edit);
    }

    @DeleteMapping("/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void archive(@PathVariable long id) {
        inventory.archive(id);
    }

    @PostMapping("/products/{id}/movements")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void move(@PathVariable long id, @Valid @RequestBody InventoryService.Change change) {
        inventory.move(id, change);
    }

    @PostMapping("/products/{id}/advice")
    Advisor.Advice advice(@PathVariable long id, @RequestParam(defaultValue = "7") int horizon) {
        return advisor.explain(inventory.find(id, horizon), horizon);
    }
}

@RestControllerAdvice
class Errors {
    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail status(ResponseStatusException e) {
        return e.getBody();
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ProblemDetail duplicate() {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, "That SKU is already in use or archived");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalid(MethodArgumentNotValidException e) {
        var field = e.getBindingResult().getFieldErrors().getFirst();
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, field.getField() + " " + field.getDefaultMessage());
    }
}
