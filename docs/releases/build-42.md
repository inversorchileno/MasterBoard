# Master Board V2.42

**Mejoras**

- **Barra de Modo Lectura con tu Estilo barra:** la barra flotante de **Modo → Lectura** ahora usa los mismos colores (interior y borde), opacidad y puntas redondeadas que configures en **Personalización → Estilo barra**, actualizándose al instante y ajustando el contraste del texto e íconos automáticamente.
- **Guardar diseños desde cero editables (`.ubz`):**
  - **Guardar (`Ctrl+S`)** en una pizarra creada desde cero guarda el diseño completo como archivo editable **`.ubz`** (con todas las páginas y cada trazo/objeto por separado). La primera vez pide nombre y carpeta; las siguientes sobrescribe ese mismo `.ubz` al instante y en silencio.
  - Al reabrir un `.ubz` (Abrir/Importar, Archivos recientes o doble clic), todos los elementos vuelven editables y la pestaña queda vinculada a ese archivo.
  - **Guardar como (`Ctrl+Mayús+S`)** en una pizarra sugiere exportar en formatos populares (**PNG**, **JPEG**, **PDF**) o guardar otra copia **`.ubz`**, sin perder el vínculo con el `.ubz` editable para el próximo `Ctrl+S`. En PDFs abiertos, Guardar y Guardar como funcionan como siempre.

**Correcciones**

- **Herramienta Medir en PDFs con zoom y desplazamiento:** al hacer zoom y desplazarse en un plano PDF, la capa de medición y la ventanita **Distancia** ya no se corren fuera de lugar ni se corta la línea de referencia al acercar el puntero hacia las cotas. Además, la rueda del mouse y `Ctrl + rueda` (zoom) siguen funcionando mientras mides, con mayor precisión en zoom alto.
- **Mantener posición y zoom exactos al cambiar de pestaña:** al alternar entre varios PDFs abiertos en modo simple (incluidos planos arquitectónicos pesados con mucho zoom y desplazamiento), cada pestaña recuerda y restaura exactamente la misma sección y nivel de zoom donde la dejaste, incluso si se libera caché de páginas entre cambios.

---
**Descargas:** Windows: `MasterBoard-windows.zip` · macOS con chip Apple (M1, M2…): `MasterBoard-macos-apple-silicon.dmg` · macOS con Intel: `MasterBoard-macos-intel.dmg` · Linux: `MasterBoard-linux-x86_64.AppImage`.

**Aviso de seguridad:** la primera vez, Windows («Windows protegió su PC»: Más información → Ejecutar de todas formas) y macOS («no se puede verificar al desarrollador»: clic derecho → Abrir) muestran un aviso, porque Master Board no está firmado con un certificado de pago. Es un proyecto gratuito y de código abierto; el detalle está en la página principal del repositorio.
