## Historia de usuario

HU-xx

## Descripción

<!-- Qué cambia y por qué -->

## Cómo probar

<!-- Pasos para validar el criterio de la historia -->

## Definición de Terminado

- [ ] Compila
- [ ] Pasa lint y pruebas
- [ ] Cumple el criterio de validación de la historia
- [ ] Respeta [CONVENCIONES.md](../CONVENCIONES.md)

## Reglas principales de este repositorio

- [ ] Sin entidades en la API, sin inyección por campo, sin lógica en controladores
- [ ] El `consultorioId` sale de `TenantContext`, nunca de la petición
- [ ] Toda regla de negocio y filtro por consultorio tiene prueba
- [ ] Sin secretos, sin `console.log`/`System.out.println`, sin código comentado
- [ ] Sin datos personales o clínicos en logs
