import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { CommunityService } from '../../services/community.service';
import { CreateCommunityRequest } from '../../models/community.model';

@Component({
  selector: 'app-create-community',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterModule],
  templateUrl: './create-community.component.html',
  styleUrls: ['./create-community.component.css']
})
export class CreateCommunityComponent {
  communityForm: FormGroup;
  isLoading = false;
  errorMessage: string | null = null;

  constructor(
    private fb: FormBuilder,
    private communityService: CommunityService,
    private router: Router
  ) {
    this.communityForm = this.fb.group({
      name: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(25)]],
      description: ['', [Validators.required, Validators.maxLength(500)]],
      visibility: ['PUBLIC', [Validators.required]]
    });
  }

  get f() {
    return this.communityForm.controls;
  }

  setVisibility(type: 'PUBLIC' | 'PRIVATE'): void {
    this.communityForm.patchValue({ visibility: type });
  }

  onSubmit(): void {
    if (this.communityForm.invalid) {
      this.communityForm.markAllAsTouched();
      return;
    }

    this.isLoading = true;
    this.errorMessage = null;

    let name = this.communityForm.value.name.trim();
    if (!name.startsWith('r/')) {
      name = `r/${name}`;
    }

    const payload: CreateCommunityRequest = {
      name: name,
      description: this.communityForm.value.description.trim(),
      visibility: this.communityForm.value.visibility
    };

    this.communityService.createCommunity(payload).subscribe({
      next: (created) => {
        this.isLoading = false;
        this.router.navigate(['/communities', created.id]);
      },
      error: (err) => {
        this.isLoading = false;
        this.errorMessage = err.error?.message || err.error?.error || 'Failed to create community. Name may already be taken.';
      }
    });
  }
}
