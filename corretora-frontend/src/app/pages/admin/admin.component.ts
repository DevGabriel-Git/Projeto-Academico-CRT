import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { IconComponent } from '../../shared/icon.component';
import { DialogComponent } from '../../shared/dialog.component';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { environment } from '../../../environments/environment';
import { UserSession } from '../../services/auth.service';
import { UiPreferences } from '../../services/ui-preferences.service';

interface UsersPage {
  items: UserSession[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

@Component({
  selector: 'app-admin',
  standalone: true,
  imports: [CommonModule, FormsModule, IconComponent, DialogComponent],
  templateUrl: './admin.component.html',
})
export class AdminComponent implements OnInit {
  users: UserSession[] = [];
  query = '';
  profile = '';
  get filteredUsers() {
    return this.users.filter(
      (user) =>
        (!this.profile || user.perfil === this.profile) &&
        `${user.nome} ${user.email}`.toLowerCase().includes(this.query.trim().toLowerCase()),
    );
  }
  page = 0;
  totalPages = 0;
  totalElements = 0;
  loading = false;
  error = '';
  editorOpen = false;
  editing: UserSession | null = null;
  deleting: UserSession | null = null;
  saving = false;
  actionError = '';
  form = { nome: '', email: '', cpf: '', senha: '', perfil: 'USER' as UserSession['perfil'] };
  private readonly usersUrl = environment.apiUrl + '/admin/usuarios';

  constructor(
    private http: HttpClient,
    private changes: ChangeDetectorRef,
    private ui: UiPreferences,
  ) {}

  ngOnInit(): void {
    this.loadPage(0);
  }

  openEditor(user: UserSession | null = null): void {
    this.editing = user;
    this.form = {
      nome: user?.nome ?? '',
      email: user?.email ?? '',
      cpf: '',
      senha: '',
      perfil: user?.perfil ?? 'USER',
    };
    this.actionError = '';
    this.editorOpen = true;
  }

  save(): void {
    if (this.saving) return;
    const { nome, email, cpf, senha, perfil } = this.form;
    const digits = cpf.replace(/\D/g, '');
    if ((!this.editing || cpf) && digits.length !== 11) {
      this.actionError = 'Informe um CPF com 11 dígitos.';
      return;
    }
    if ((!this.editing || senha) && (senha.length < 12 || !senha.trim() || new TextEncoder().encode(senha).length > 72)) {
      this.actionError = 'Use uma senha com pelo menos 12 caracteres e até 72 bytes.';
      return;
    }
    const payload = { nome: nome.trim(), email: email.trim(), cpf: digits || null, senha: senha || null, perfil };
    const request = this.editing
      ? this.http.put<UserSession>(`${this.usersUrl}/${this.editing.id}`, payload)
      : this.http.post<UserSession>(this.usersUrl, payload);
    this.saving = true;
    this.actionError = '';
    request.subscribe({
      next: () => {
        this.saving = false;
        this.editorOpen = false;
        this.form.senha = '';
        this.ui.notify(this.editing ? 'Conta atualizada.' : 'Conta criada.');
        this.loadPage(this.editing ? this.page : Math.floor(this.totalElements / 20));
      },
      error: (error: HttpErrorResponse) => this.showActionError(error, 'Confira o nome, o e-mail, o CPF, a senha e o perfil da conta.'),
    });
  }

  confirmDelete(user: UserSession): void {
    this.actionError = '';
    this.deleting = user;
  }

  remove(): void {
    if (!this.deleting || this.saving) return;
    this.saving = true;
    this.actionError = '';
    this.http.delete(`${this.usersUrl}/${this.deleting.id}`).subscribe({
      next: () => {
        this.saving = false;
        this.deleting = null;
        this.ui.notify('Conta excluída.');
        this.loadPage(this.users.length === 1 && this.page > 0 ? this.page - 1 : this.page);
      },
      error: (error: HttpErrorResponse) => this.showActionError(error, 'Não foi possível excluir esta conta.'),
    });
  }

  private showActionError(error: HttpErrorResponse, fallback: string): void {
    this.saving = false;
    this.actionError = error.error?.message || fallback;
    this.changes.detectChanges();
  }

  loadPage(page: number): void {
    if (this.loading || page < 0) return;
    this.loading = true;
    this.error = '';
    this.http
      .get<UsersPage>(environment.apiUrl + '/admin/usuarios', { params: { page, size: 20 } })
      .subscribe({
        next: (response) => {
          this.users = response.items;
          this.query = '';
          this.profile = '';
          this.page = response.page;
          this.totalPages = response.totalPages;
          this.totalElements = response.totalElements;
          this.loading = false;
          this.changes.detectChanges();
        },
        error: (error: HttpErrorResponse) => {
          this.users = [];
          this.error =
            error.status === 403
              ? 'Acesso restrito a administradores.'
              : 'Não foi possível carregar os usuários.';
          this.loading = false;
          this.changes.detectChanges();
        },
      });
  }
}
