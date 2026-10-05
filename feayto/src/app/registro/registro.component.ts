import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGoup, ReactiveFormsModule, Validators } from '@angular/forms';


@Component({
  selector: 'app-registro',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './registro.component.html',
  styleUrl: './registro.component.scss'
})
export class RegistroComponent {
  private fb = inject(FormBuilder);
  registroForm: FormGroup;
  
    constructor() {
    
  this.registroForm = this.fb.group({
    
    nombre: ['', Validators.required],
    email: ['',[Validators.required, Validators.email]]
    });
  }
}

esSubmit(){
  
  if(this.registroForm.invalid){
    this.registroForm.markAllAsTouched();
    return;
  }
}

onSubmit() {
  if (this.registroForm.invalid) return;

  this.usuarioService.registerMunicipio(this.registroForm.value).subscribe({
    next: () => {
      this.successMessage = '¡Registro completado!';
      this.registroForm.reset();
    },
    error: (err: HttpErrorResponse) => {
      this.errorMessage = err.error.message || 'Error en el servidor.';
    }
  });
}
