import { Component, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../services/auth.service';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="min-h-screen flex items-center justify-center bg-slate-50 dark:bg-[#0a0b0e] py-12 px-4">
      <div class="bg-white dark:bg-[#0d0f14] p-8 rounded-xl border border-orange-500 dark:border-[#1e2330] w-full max-w-lg shadow-lg">
        <div class="text-center mb-8">
          <div class="w-12 h-12 rounded-lg bg-gradient-to-br from-[#00d4aa] to-[#0099ff] mx-auto flex items-center justify-center font-bold text-black text-xl mb-4">C</div>
          <h1 class="text-2xl font-bold text-slate-800 dark:text-white">Abra sua conta</h1>
          <p class="text-slate-500 text-sm mt-2">Preencha seus dados para começar a investir</p>
        </div>
        
        <form (ngSubmit)="onSubmit(emailInput)" class="space-y-4">
          <div>
            <label for="register-name" class="block text-xs font-semibold text-slate-600 uppercase tracking-wider mb-2">Nome Completo</label>
            <input id="register-name" type="text" [(ngModel)]="user.nome" name="nome" autocomplete="name" required maxlength="120"
                   class="w-full bg-slate-50 dark:bg-[#0a0b0e] border border-orange-200 dark:border-[#1e2330] rounded-lg px-4 py-3 text-slate-800 dark:text-white text-sm focus:border-orange-500 focus:ring-1 focus:ring-orange-500 outline-none transition-all"
                   placeholder="Digite seu nome completo" />
          </div>

          <div>
            <label for="register-cpf" class="block text-xs font-semibold text-slate-600 uppercase tracking-wider mb-2">CPF</label>
            <input id="register-cpf" #cpfInput type="text" [value]="user.cpf" (input)="formatarCpf(cpfInput)" name="cpf" inputmode="numeric" required
                   class="w-full bg-slate-50 dark:bg-[#0a0b0e] border border-orange-200 dark:border-[#1e2330] rounded-lg px-4 py-3 text-slate-800 dark:text-white text-sm focus:border-orange-500 focus:ring-1 focus:ring-orange-500 outline-none transition-all"
                   placeholder="000.000.000-00" />
          </div>
          
          <div>
            <label for="register-email" class="block text-xs font-semibold text-slate-600 uppercase tracking-wider mb-2">E-mail</label>
            <input id="register-email" #emailInput type="email" [(ngModel)]="user.email" name="email" autocomplete="email" required maxlength="254"
                   class="w-full bg-slate-50 dark:bg-[#0a0b0e] border border-orange-200 dark:border-[#1e2330] rounded-lg px-4 py-3 text-slate-800 dark:text-white text-sm focus:border-orange-500 focus:ring-1 focus:ring-orange-500 outline-none transition-all"
                   placeholder="Digite seu melhor e-mail" />
          </div>

          <div>
            <label for="register-password" class="block text-xs font-semibold text-slate-600 uppercase tracking-wider mb-2">Senha</label>
            <input id="register-password" type="password" [(ngModel)]="user.senha" name="senha" autocomplete="new-password" aria-describedby="register-password-hint" required minlength="12" maxlength="72"
                   class="w-full bg-slate-50 dark:bg-[#0a0b0e] border border-orange-200 dark:border-[#1e2330] rounded-lg px-4 py-3 text-slate-800 dark:text-white text-sm focus:border-orange-500 focus:ring-1 focus:ring-orange-500 outline-none transition-all"
                   placeholder="Mínimo de 12 caracteres" />
            <p id="register-password-hint" class="mt-2 text-xs text-slate-600 dark:text-slate-400">
              Use de 12 a 72 caracteres. Maiúsculas, números e símbolos são opcionais.
              Acentos e emojis podem atingir o limite de 72 bytes mais cedo.
            </p>
          </div>

          <div *ngIf="error" role="alert" class="bg-red-50 dark:bg-red-900/20 text-red-600 dark:text-red-400 p-3 rounded-lg text-sm border border-red-200 dark:border-red-800/30">
            {{ error }}
          </div>

          <button type="submit" [disabled]="loading"
                  class="w-full bg-orange-500 text-white font-bold rounded-lg py-3 hover:bg-orange-600 transition-colors disabled:opacity-50 mt-6 shadow-sm">
            {{ loading ? 'Criando conta...' : 'Criar Conta' }}
          </button>
        </form>
        
        <div class="mt-8 text-center text-sm text-slate-600">
          Já possui conta? 
          <a routerLink="/login" class="text-orange-500 hover:text-orange-600 font-semibold ml-1">Fazer login</a>
        </div>
      </div>
    </div>
  `
})
export class RegisterComponent {
  user = { nome: '', email: '', cpf: '', senha: '' };
  loading = false;
  error = '';

  constructor(private authService: AuthService, private router: Router, private cdr: ChangeDetectorRef) {}

  formatarCpf(input: HTMLInputElement): void {
    const digits = input.value.replace(/\D/g, '').slice(0, 11);
    this.user.cpf = digits
      .replace(/^(\d{3})(\d)/, '$1.$2')
      .replace(/^(\d{3}\.\d{3})(\d)/, '$1.$2')
      .replace(/^(\d{3}\.\d{3}\.\d{3})(\d)/, '$1-$2');
    input.value = this.user.cpf;
  }

  validarCpf(cpf: string): boolean {
    cpf = cpf.replace(/\D/g, '');
    if (cpf.length !== 11 || /^(\d)\1{10}$/.test(cpf)) return false;
    let soma = 0;
    for (let i = 1; i <= 9; i++) soma += parseInt(cpf.substring(i - 1, i)) * (11 - i);
    let resto = (soma * 10) % 11;
    if (resto === 10 || resto === 11) resto = 0;
    if (resto !== parseInt(cpf.substring(9, 10))) return false;
    soma = 0;
    for (let i = 1; i <= 10; i++) soma += parseInt(cpf.substring(i - 1, i)) * (12 - i);
    resto = (soma * 10) % 11;
    if (resto === 10 || resto === 11) resto = 0;
    return resto === parseInt(cpf.substring(10, 11));
  }

  onSubmit(emailInput: HTMLInputElement) {
    const nome = this.user.nome.trim();
    const email = this.user.email.trim();
    const senha = this.user.senha;
    if (!nome || nome.length > 120) {
      this.error = 'Informe seu nome completo com até 120 caracteres.';
      return;
    }
    if (!email || email.length > 254 || emailInput.validity.typeMismatch) {
      this.error = 'Informe um endereço de e-mail válido.';
      return;
    }
    
    const cpfLimpo = this.user.cpf.replace(/\D/g, '');
    if (!this.validarCpf(cpfLimpo)) {
      this.error = 'Informe um CPF válido com 11 dígitos.';
      return;
    }
    if (senha.length < 12 || !senha.trim()) {
      this.error = 'Use pelo menos 12 caracteres na senha. Maiúsculas são opcionais.';
      return;
    }
    if (new TextEncoder().encode(senha).length > 72) {
      this.error = 'A senha ultrapassa 72 bytes. Encurte a senha ou use menos acentos e emojis.';
      return;
    }

    this.loading = true;
    this.error = '';
    this.authService.register({ nome, email, cpf: cpfLimpo, senha }).subscribe({
      next: () => {
        this.loading = false;
        this.cdr.detectChanges();
        this.router.navigate(['/dashboard']);
      },
      error: (e) => {
        this.error = e.status === 400
          ? 'Confira os dados do cadastro. Se você já tem uma conta, tente fazer login.'
          : 'Não foi possível criar a conta agora. Tente novamente.';
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }
}
