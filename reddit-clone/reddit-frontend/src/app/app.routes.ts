import { Routes } from '@angular/router';
import { FeedComponent } from './components/feed/feed.component';
import { LoginComponent } from './components/login/login.component';
import { RegisterComponent } from './components/register/register.component';
import { CommunityListComponent } from './components/community-list/community-list.component';
import { CommunityDetailComponent } from './components/community-detail/community-detail.component';
import { CreateCommunityComponent } from './components/create-community/create-community.component';
import { CreatePostComponent } from './components/create-post/create-post.component';
import { PostDetailComponent } from './components/post-detail/post-detail.component';
import { SearchResultsComponent } from './components/search-results/search-results.component';
import { authGuard } from './guards/auth.guard';

/**
 * Angular Application Routes (including Deep Linking)
 */
export const routes: Routes = [
  { path: '', component: FeedComponent, title: 'Reddit Clone - Home' },
  { path: 'login', component: LoginComponent, title: 'Log In - Reddit Clone' },
  { path: 'register', component: RegisterComponent, title: 'Sign Up - Reddit Clone' },
  { path: 'search', component: SearchResultsComponent, title: 'Search Results - Reddit Clone' },
  { path: 'communities', component: CommunityListComponent, title: 'Communities - Reddit Clone' },
  {
    path: 'communities/create',
    component: CreateCommunityComponent,
    canActivate: [authGuard],
    title: 'Create Community - Reddit Clone'
  },
  { path: 'communities/:id', component: CommunityDetailComponent, title: 'Community - Reddit Clone' },
  {
    path: 'posts/create',
    component: CreatePostComponent,
    canActivate: [authGuard],
    title: 'Create Post - Reddit Clone'
  },
  {
    path: 'submit',
    redirectTo: 'posts/create',
    pathMatch: 'full'
  },
  { path: 'posts/:id', component: PostDetailComponent, title: 'Post - Reddit Clone' },
  { path: 'posts/:postId/comments/:commentId', component: PostDetailComponent, title: 'Comment Thread - Reddit Clone' },
  { path: '**', redirectTo: '' }
];
