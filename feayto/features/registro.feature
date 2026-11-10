# language: es

Característica: Registro de usuarios
  Como empleado de ayuntamiento
  Quiero registrarme en la aplicación
  Para poder acceder a sus funcionalidades

  Esquema del escenario: Registro con distintas combinaciones de datos
    Dado que el usuario está en la página de registro
    Cuando introduce el nombre "<nombre>", los apellidos "<apellidos>" y el email "<email>"
    Y introduce el municipio "<municipio>"
    Y introduce la contraseña "<pwd1>" y la confirmación "<pwd2>"
    Y pulsa el botón de registrarse
    Entonces se valida el formulario de registro

    Ejemplos:
      | nombre | apellidos    | email         | municipio | pwd1     | pwd2     |
      | Pepe   | Pérez García | pepe@pepe.com | Luciana   | Pepe1234 | Pepe1234 |
      | Pepe   | Pérez García | pepe@pepe.com | Luciana   | Pepe1234 | Ana12345 |
      | Pepe   | Pérez García | pepe@pepe.com | Luciana   | Ana12345 | Pepe1234 |
      | Pepe   | Pérez García | pepe@pepe.com | Luciana   | Ana12345 | Ana12345 |
      | Pepe   | Pérez García | pepe@pepe.com | Madrid    | Pepe1234 | Pepe1234 |
      | Pepe   | Pérez García | pepe@pepe.com | Madrid    | Pepe1234 | Ana12345 |
      | Pepe   | Pérez García | pepe@pepe.com | Madrid    | Ana12345 | Pepe1234 |
      | Pepe   | Pérez García | pepe@pepe.com | Madrid    | Ana12345 | Ana12345 |
      | Ana    | López Martín | ana@ana.es    | Luciana   | Pepe1234 | Pepe1234 |
      | Ana    | López Martín | ana@ana.es    | Luciana   | Pepe1234 | Ana12345 |
      | Ana    | López Martín | ana@ana.es    | Luciana   | Ana12345 | Pepe1234 |
      | Ana    | López Martín | ana@ana.es    | Luciana   | Ana12345 | Ana12345 |
      | Ana    | López Martín | ana@ana.es    | Madrid    | Pepe1234 | Pepe1234 |
      | Ana    | López Martín | ana@ana.es    | Madrid    | Pepe1234 | Ana12345 |
      | Ana    | López Martín | ana@ana.es    | Madrid    | Ana12345 | Pepe1234 |
      | Ana    | López Martín | ana@ana.es    | Madrid    | Ana12345 | Ana12345 |
