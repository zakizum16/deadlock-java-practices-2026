package ru.etu.deadlock.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.etu.deadlock.rest.PageResult;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {
    public record Create(
            @Email @NotBlank @Pattern(regexp = "[A-Za-z0-9._+%-]+@[A-Za-z0-9.-]+") @Size(max = 254) String email,
            @NotBlank @Size(min = 12, max = 72) String password) {
    }

    public record Reset(@NotBlank @Size(min = 12, max = 72) String password) {
    }

    public record View(String email, String role) {
        static View of(WebAccount account) {
            return new View(account.getEmail(), account.getRole());
        }
    }

    private final AccountManagement accounts;

    public AccountController(AccountManagement accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public PageResult<View> list(@RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "20") int size) {
        return PageResult.from(accounts.list(page, size), View::of);
    }

    @GetMapping("/{email}")
    public View get(@PathVariable String email) {
        return View.of(accounts.get(email));
    }

    @PostMapping
    public ResponseEntity<View> create(@Valid @RequestBody Create input) {
        View view = View.of(accounts.create(input.email(), input.password()));
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .pathSegment(view.email()).build().encode().toUri();
        return ResponseEntity.created(location).body(view);
    }

    @PutMapping("/{email}")
    public View reset(@PathVariable String email, @Valid @RequestBody Reset input) {
        return View.of(accounts.reset(email, input.password()));
    }

    @DeleteMapping("/{email}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String email) {
        accounts.delete(email);
    }
}
