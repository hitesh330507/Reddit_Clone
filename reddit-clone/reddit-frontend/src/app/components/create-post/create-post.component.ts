import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { PostService } from '../../services/post.service';
import { CommunityService } from '../../services/community.service';
import { AuthService } from '../../services/auth.service';
import { Community } from '../../models/community.model';

@Component({
  selector: 'app-create-post',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterModule],
  templateUrl: './create-post.component.html',
  styleUrls: ['./create-post.component.css']
})
export class CreatePostComponent implements OnInit {
  postForm: FormGroup;
  communities: Community[] = [];
  isLoading = false;
  errorMessage: string | null = null;

  constructor(
    private fb: FormBuilder,
    private postService: PostService,
    private communityService: CommunityService,
    private authService: AuthService,
    private router: Router,
    private route: ActivatedRoute
  ) {
    this.postForm = this.fb.group({
      communityId: ['', Validators.required],
      title: ['', [Validators.required, Validators.maxLength(300)]],
      body: ['', Validators.required],
      postType: ['TEXT', Validators.required]
    });
  }

  ngOnInit(): void {
    this.loadCommunities();
  }

  get f() {
    return this.postForm.controls;
  }

  loadCommunities(): void {
    this.communityService.listCommunities(0, 100).subscribe({
      next: (page) => {
        this.communities = page.content || [];
        this.handleQueryParam();
      },
      error: () => {
        this.communities = [];
      }
    });
  }

  private handleQueryParam(): void {
    const paramCommId = this.route.snapshot.queryParams['communityId'];
    if (paramCommId) {
      this.postForm.patchValue({ communityId: Number(paramCommId) });
    } else if (this.communities.length > 0) {
      this.postForm.patchValue({ communityId: this.communities[0].id });
    }
  }

  onSubmit(): void {
    if (this.postForm.invalid) {
      this.postForm.markAllAsTouched();
      return;
    }

    this.isLoading = true;
    this.errorMessage = null;

    const payload = {
      ...this.postForm.value,
      communityId: Number(this.postForm.value.communityId)
    };

    this.postService.createPost(payload).subscribe({
      next: (created) => {
        this.isLoading = false;
        this.router.navigate(['/posts', created.id]);
      },
      error: (err) => {
        this.isLoading = false;
        if (err.error?.details) {
          const detailMessages = Object.values(err.error.details).join(', ');
          this.errorMessage = detailMessages;
        } else {
          this.errorMessage =
            err.error?.message ||
            err.error?.error ||
            'Failed to publish post. Ensure you are a member of this community.';
        }
      }
    });
  }
}
