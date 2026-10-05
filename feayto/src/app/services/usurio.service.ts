import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

export interface REgistroRequest{
	nombre; string; apellidos; string; email; string;
	municipio; string; latitud; string; number; longitud; number;
	pwd1; string; pwd2; string;
}	




@Injectable({
  providedIn: 'root'
})
export class UsurioService {
	
	private http = inject(HttpClient);
	private apiUrl = '${environment.beusuUrl}/users';


	registerMunicipio(request; RegistroRequest){

		return this.http.put('${this.apiUrl}/registerMunicipio', request);	

	}
  constructor() { }
}
