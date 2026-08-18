import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { AuthService } from '../../services/auth.service';

/**
 * Angular Concept: Reactive Forms
 *
 * Reactive forms provide a model-driven approach to handling form inputs whose values change over time.
 * - `FormGroup`: Tracks the value and validity state of a group of FormControl instances.
 * - `FormBuilder`: Syntactic sugar to configure FormGroup and FormControl with Validators.
 */
@Component({
  selector: 'app-register',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterModule],
  templateUrl: './register.component.html',
  styleUrls: ['./register.component.css']
})
export class RegisterComponent {
  registerForm: FormGroup;
  isLoading = false;
  errorMessage: string | null = null;

  constructor(
    private fb: FormBuilder,
    private authService: AuthService,
    private router: Router
  ) {
    this.registerForm = this.fb.group({
      username: ['', [Validators.required, Validators.minLength(3)]],
      email: ['', [Validators.required, Validators.email]],
      password: ['', [Validators.required, Validators.minLength(8)]]
    });
  }

  get f() {
    return this.registerForm.controls;
  }

  onSubmit(): void {
    if (this.registerForm.invalid) {
      this.registerForm.markAllAsTouched();
      return;
    }

    this.isLoading = true;
    this.errorMessage = null;

    this.authService.register(this.registerForm.value).subscribe({
      next: () => {
        this.isLoading = false;
        this.router.navigate(['/']);
      },
      error: (err) => {
        this.isLoading = false;
        if (err.status === 409) {
          this.errorMessage = err.error?.message || err.error?.error || 'Username or email already exists. Please choose another.';
        } else if (err.error?.details) {
          const detailMessages = Object.values(err.error.details).join(', ');
          this.errorMessage = detailMessages || err.error?.message || err.error?.error || 'Validation failed. Please check your inputs.';
        } else if (err.error?.message && typeof err.error.message === 'string') {
          this.errorMessage = err.error.message;
        } else if (err.error?.error && typeof err.error.error === 'string') {
          this.errorMessage = err.error.error;
        } else {
          this.errorMessage = 'Registration failed. Please check your details.';
        }
      }
    });
  }
}
