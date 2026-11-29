# Master Board V2.40

**Arreglo**

- **Cierres inesperados al cambiar de pestaña:** el programa podía cerrarse después de buscar una palabra en un PDF grande y luego seguir trabajando en otras pestañas o páginas. El resaltado amarillo de la búsqueda se borraba mal y, más tarde, al liberar memoria, el programa intentaba borrarlo otra vez. Se corrigió eso y el mismo error en otros cuatro lugares: el lazo del selector, deshacer un trazo que cruza de una hoja a otra, convertir comentarios en imagen y cortar trazos entre hojas.

---
**Descargas:** Windows: `MasterBoard-windows.zip` · macOS con chip Apple (M1, M2…): `MasterBoard-macos-apple-silicon.dmg` · macOS con Intel: `MasterBoard-macos-intel.dmg` · Linux: `MasterBoard-linux-x86_64.AppImage`.

**Aviso de seguridad:** la primera vez, Windows («Windows protegió su PC»: Más información → Ejecutar de todas formas) y macOS («no se puede verificar al desarrollador»: clic derecho → Abrir) muestran un aviso, porque Master Board no está firmado con un certificado de pago. Es un proyecto gratuito y de código abierto; el detalle está en la página principal del repositorio.
