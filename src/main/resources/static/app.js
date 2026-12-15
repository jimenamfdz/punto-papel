const form = document.querySelector('#producto-form');
const productList = document.querySelector('#product-list');
const loading = document.querySelector('#loading');
const count = document.querySelector('#product-count');
const message = document.querySelector('#form-message');
const cancelButton = document.querySelector('#cancelar');
const formTitle = document.querySelector('#form-title');
const formMode = document.querySelector('#form-mode');
const saveButton = document.querySelector('#guardar');
const saleForm = document.querySelector('#venta-form');
const saleProduct = document.querySelector('#venta-producto');
const saleQuantity = document.querySelector('#venta-cantidad');
const saleMessage = document.querySelector('#venta-message');
const filterForm = document.querySelector('#filters-form');
const filterProduct = document.querySelector('#filter-producto');
const filterFrom = document.querySelector('#filter-desde');
const filterTo = document.querySelector('#filter-hasta');
const salesList = document.querySelector('#sales-list');
const loginPanel = document.querySelector('#login-panel');
const appContent = document.querySelector('#app-content');
const loginForm = document.querySelector('#login-form');
const loginUser = document.querySelector('#login-user');
const loginPassword = document.querySelector('#login-password');
const loginMessage = document.querySelector('#login-message');
const currentUserBadge = document.querySelector('#current-user');
const logoutButton = document.querySelector('#logout');
const userForm = document.querySelector('#user-form');
const userList = document.querySelector('#user-list');
const userAdminMessage = document.querySelector('#user-admin-message');
const accountPanel = document.querySelector('#account-panel');
const passwordForm = document.querySelector('#password-form');
const passwordMessage = document.querySelector('#password-message');
let currentUser = null;

function authHeader() {
  const credentials = sessionStorage.getItem('punto-papel-credentials');
  return credentials ? { Authorization: `Basic ${credentials}` } : {};
}

function toBase64(value) {
  const bytes = new TextEncoder().encode(value);
  let binary = '';
  bytes.forEach(byte => { binary += String.fromCharCode(byte); });
  return btoa(binary);
}

async function apiFetch(url, options = {}) {
  const headers = { ...(options.headers || {}), ...authHeader() };
  const response = await fetch(url, { ...options, headers });
  if (response.status === 401) {
    endSession('La sesión expiró. Vuelve a iniciar sesión.');
  }
  return response;
}

function endSession(messageText = '') {
  sessionStorage.removeItem('punto-papel-credentials');
  sessionStorage.removeItem('punto-papel-user');
  currentUser = null;
  clearPurchases();
  panelVersion++;
  dashboard.classList.add('hidden');
  dashboardBody.replaceChildren();
  document.querySelector('#panel-date').textContent = '';
  resetForm();
  resetCart();
  renderProducts([]);
  clearCatalogFilters();
  appContent.classList.add('hidden');
  document.querySelector('.reports').classList.add('hidden');
  document.querySelector('#user-admin').classList.add('hidden');
  accountPanel.classList.add('hidden');
  filterForm.reset();
  salesList.replaceChildren();
  userList.replaceChildren();
  userForm.reset();
  userAdminMessage.textContent = "";
  loginPanel.classList.remove('hidden');
  currentUserBadge.classList.add('hidden');
  logoutButton.classList.add('hidden');
  if (messageText) {
    loginMessage.textContent = messageText;
    loginMessage.classList.add('error');
  }
}

function startSession(credentials, user) {
  sessionStorage.setItem('punto-papel-credentials', credentials);
  sessionStorage.setItem('punto-papel-user', JSON.stringify(user));
  currentUser = user;
  loginPanel.classList.add('hidden');
  appContent.classList.remove('hidden');
  document.querySelector('.reports').classList.remove('hidden');
  currentUserBadge.textContent = `${user.nombreUsuario} · ${user.rol}`;
  currentUserBadge.classList.remove('hidden');
  logoutButton.classList.remove('hidden');
  accountPanel.classList.remove('hidden');
  document.querySelectorAll('.admin-only').forEach(element => {
    element.classList.toggle('hidden', user.rol !== 'ADMIN');
  });
  if (user.rol === 'ADMIN') {
    loadUsers();
    loadDashboard();
  }
}

loginForm.addEventListener('submit', async event => {
  event.preventDefault();
  loginMessage.textContent = 'Validando…';
  loginMessage.classList.remove('error');
  const username = loginUser.value.trim();
  const password = loginPassword.value;
  try {
    const response = await fetch('/api/usuarios/login', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ nombreUsuario: username, password })
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.mensaje || 'No se pudo iniciar sesión.');
    startSession(toBase64(`${username.toLowerCase()}:${password}`), body);
    loginForm.reset();
    await loadProducts();
    await loadSales();
  } catch (error) {
    loginMessage.textContent = error.message;
    loginMessage.classList.add('error');
  }
});

logoutButton.addEventListener('click', () => endSession());

const fields = {
  id: document.querySelector('#producto-id'),
  nombre: document.querySelector('#nombre'),
  categoria: document.querySelector('#categoria'),
  precio: document.querySelector('#precio'),
  existencias: document.querySelector('#existencias')
};

function showMessage(text, error = false) {
  message.textContent = text;
  message.classList.toggle('error', error);
}

function formatPrice(value) {
  return new Intl.NumberFormat('es-MX', { style: 'currency', currency: 'MXN' }).format(value);
}

const searchProduct = document.querySelector('#buscar-producto');
const categoryFilter = document.querySelector('#categoria-filtro');
const lowStockFilter = document.querySelector('#stock-bajo');
let catalog = [];

function isLowStock(product) {
  return product.existencias <= (product.stockMinimo ?? 0);
}

function clearCatalogFilters() {
  searchProduct.value = '';
  categoryFilter.value = '';
  lowStockFilter.checked = false;
  renderCatalog();
}

searchProduct.addEventListener('input', renderCatalog);
categoryFilter.addEventListener('change', renderCatalog);
lowStockFilter.addEventListener('change', renderCatalog);
document.querySelector('#limpiar-catalogo').addEventListener('click', clearCatalogFilters);

function renderCatalog() {
  const query = searchProduct.value.trim().toLowerCase();
  const products = catalog.filter(product =>
    product.nombre.toLowerCase().includes(query) &&
    (!categoryFilter.value || (product.categoria || '').toLowerCase() === categoryFilter.value) &&
    (!lowStockFilter.checked || isLowStock(product))
  );
  loading.classList.toggle('hidden', products.length > 0);
  loading.textContent = catalog.length ? 'No hay productos que coincidan con los filtros.' : 'Aún no hay productos registrados.';
  count.textContent = `${products.length} ${products.length === 1 ? 'producto' : 'productos'}`;
  const editButton = currentUser?.rol === 'ADMIN'
    ? product => `<button class="button edit" type="button" data-edit="${product.id}">Editar</button>`
    : () => '';
  productList.innerHTML = products.map(product => `
    <article class="product-card">
      <p class="product-category">${escapeHtml(product.categoria || 'Sin categoría')}</p>
      <h3>${escapeHtml(product.nombre)}</h3>
      <div class="product-meta"><span class="product-price">${formatPrice(product.precio)}</span><span class="stock${isLowStock(product) ? ' low' : ''}">${product.existencias === 0 ? 'Agotado' : product.existencias + ' disponibles' + (isLowStock(product) ? ' · Stock bajo' : '')}</span></div>
      ${editButton(product)}
    </article>`).join('');
  productList.querySelectorAll('[data-edit]').forEach(button => {
    button.addEventListener('click', () => editProduct(products.find(item => item.id === button.dataset.edit)));
  });
}

function renderProducts(products) {
  catalog = products;
  renderCart();
  const selected = categoryFilter.value;
  const categories = new Map();
  for (const { categoria } of products) {
    if (categoria) categories.set(categoria.toLowerCase(), categoria);
  }
  const suggestions = document.querySelector('#categorias');
  suggestions.replaceChildren();
  categoryFilter.replaceChildren(new Option('Todas las categorías', ''));
  for (const key of [...categories.keys()].sort((a, b) => a.localeCompare(b, 'es'))) {
    const label = categories.get(key);
    suggestions.append(new Option(label, label));
    categoryFilter.append(new Option(label, key));
  }
  if (categories.has(selected)) categoryFilter.value = selected;
  renderCatalog();

  const selectedSale = saleProduct.value;
  const selectedReport = filterProduct.value;
  const options = products.length ? products.map(product => `<option value="${product.id}">${escapeHtml(product.nombre)} · ${product.existencias} disponibles</option>`).join('') : '<option value="">No hay productos</option>';
  saleProduct.innerHTML = options;
  if (products.some(product => product.id === selectedSale)) saleProduct.value = selectedSale;
  filterProduct.innerHTML = '<option value="">Todos los productos</option>' + products.map(product => `<option value="${product.id}">${escapeHtml(product.nombre)}</option>`).join('');
  if (products.some(product => product.id === selectedReport)) filterProduct.value = selectedReport;
}

function escapeHtml(value) {
  return String(value).replace(/[&<>'"]/g, character => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', "'": '&#39;', '"': '&quot;' }[character]));
}

async function loadProducts() {
  try {
    const response = await apiFetch('/api/productos');
    if (!response.ok) throw new Error('No se pudieron cargar los productos.');
    renderProducts(await response.json());
  } catch (error) {
    loading.classList.remove('hidden');
    loading.textContent = error.message;
  }
}

function queryString() {
  const params = new URLSearchParams();
  if (filterProduct.value) params.set('productoId', filterProduct.value);
  if (filterFrom.value) params.set('desde', filterFrom.value);
  if (filterTo.value) params.set('hasta', filterTo.value);
  return params.toString() ? `?${params}` : '';
}

const lastTicket = document.querySelector('#ultimo-ticket');

function ticketActions(id) {
  const group = document.createElement('div');
  group.className = 'ticket-actions';
  const status = document.createElement('small');
  status.setAttribute('role', 'status');
  for (const print of [false, true]) {
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'button edit';
    button.textContent = print ? 'Imprimir' : 'Descargar PDF';
    button.addEventListener('click', async () => {
      button.disabled = true;
      status.textContent = 'Preparando ticket…';
      const preview = print ? window.open('', '_blank') : null;
      try {
        if (print && !preview) {
          status.textContent = 'Permite abrir pestañas o descarga el PDF para imprimirlo.';
          return;
        }
        if (preview) {
          preview.opener = null;
          preview.document.title = 'Ticket de Punto & Papel';
          preview.document.body.textContent = 'Preparando ticket…';
        }
        const response = await apiFetch(`/api/ventas/${id}/ticket`);
        if (!response.ok || !response.headers.get('content-type')?.startsWith('application/pdf')) {
          throw new Error();
        }
        const url = URL.createObjectURL(await response.blob());
        if (print) {
          preview.location.replace(url);
          status.textContent = 'Selecciona Imprimir en el visor de PDF.';
        } else {
          const link = document.createElement('a');
          link.href = url;
          link.download = `ticket-${id}.pdf`;
          link.click();
          status.textContent = '';
        }
        setTimeout(() => URL.revokeObjectURL(url), 120000);
      } catch {
        preview?.close();
        status.textContent = 'No se pudo abrir el ticket. Intenta de nuevo desde el historial.';
      } finally {
        button.disabled = false;
      }
    });
    group.append(button);
  }
  group.append(status);
  return group;
}

function renderSales(sales) {
  const groups = new Map();
  for (const sale of sales) {
    const key = sale.cobroId || sale.id;
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(sale);
  }
  salesList.innerHTML = sales.length ? [...groups.values()].map(lines => {
    const total = lines.reduce((sum, line) => sum + cents(line.total), 0);
    const details = lines.map(line => `<strong>${line.cantidad} × ${escapeHtml(line.nombreProducto)}</strong>`).join('');
    return `<div class="sale-row"><div>${details}<small>${new Date(lines[0].fecha).toLocaleString('es-MX')}</small></div><strong>${formatPrice(total / 100)}</strong></div>`;
  }).join('') : '<p class="empty-state">No hay ventas para estos filtros.</p>';
  const ids = [...groups.keys()];
  salesList.querySelectorAll('.sale-row').forEach((row, index) => {
    row.firstElementChild.append(ticketActions(ids[index]));
  });
}

function renderSummary(summary) {
  document.querySelector('#summary-sales').textContent = summary.totalVentas;
  document.querySelector('#summary-units').textContent = summary.unidadesVendidas;
  document.querySelector('#summary-total').textContent = formatPrice(summary.importeTotal);
  document.querySelector('#summary-products').innerHTML = summary.porProducto.length ? summary.porProducto.map(item => `
    <div class="summary-product"><span>${escapeHtml(item.nombreProducto)} · ${item.unidadesVendidas} unidades</span><strong>${formatPrice(item.importeTotal)}</strong></div>`).join('') : '<p class="empty-state">Todavía no hay ventas.</p>';
}

async function loadSales() {
  const query = queryString();
  try {
    const salesResponse = await apiFetch(`/api/ventas${query}`);
    const sales = await salesResponse.json();
    if (!salesResponse.ok) throw new Error(sales.mensaje || 'No se pudo cargar el historial.');
    renderSales(sales);
  } catch (error) {
    salesList.innerHTML = `<p class="message error">${escapeHtml(error.message)}</p>`;
    return;
  }
  if (currentUser?.rol !== 'ADMIN') return;
  try {
    const response = await apiFetch(`/api/ventas/resumen${query}`);
    if (!response.ok) throw new Error();
    renderSummary(await response.json());
  } catch {
    renderSummary({ totalVentas: '—', unidadesVendidas: '—', importeTotal: 0, porProducto: [] });
    document.querySelector('#summary-total').textContent = '—';
    document.querySelector('#summary-products').textContent = 'No se pudo cargar el resumen.';
  }
}

function renderUsers(users) {
  userList.innerHTML = users.map(user => `
    <div class="user-row">
      <div><strong>${escapeHtml(user.nombreUsuario)}</strong><small>${user.activo ? 'Activo' : 'Inactivo'} · creado ${new Date(user.creadoEn).toLocaleDateString('es-MX')}</small></div>
      <div class="user-actions">
        <select data-role="${user.id}" aria-label="Rol de ${escapeHtml(user.nombreUsuario)}">
          <option value="ADMIN" ${user.rol === 'ADMIN' ? 'selected' : ''}>ADMIN</option>
          <option value="VENDEDOR" ${user.rol === 'VENDEDOR' ? 'selected' : ''}>VENDEDOR</option>
        </select>
        <button class="button secondary" type="button" data-status="${user.id}" data-active="${user.activo}">${user.activo ? 'Desactivar' : 'Activar'}</button>
        <button class="button edit" type="button" data-password="${user.id}" data-username="${escapeHtml(user.nombreUsuario)}">Restablecer contraseña</button>
      </div>
    </div>`).join('');
  userList.querySelectorAll('[data-role]').forEach(select => {
    select.addEventListener('change', () => updateUserRole(select.dataset.role, select.value));
  });
  userList.querySelectorAll('[data-status]').forEach(button => {
    button.addEventListener('click', () => updateUserStatus(button.dataset.status, button.dataset.active !== 'true'));
  });
  userList.querySelectorAll('[data-password]').forEach(button => {
    button.addEventListener('click', () => resetUserPassword(button.dataset.password, button.dataset.username));
  });
}

async function loadUsers() {
  if (currentUser?.rol !== 'ADMIN') return;
  try {
    const response = await apiFetch('/api/usuarios');
    const body = await response.json().catch(() => []);
    if (!response.ok) throw new Error(body.mensaje || 'No se pudieron cargar los usuarios.');
    renderUsers(body);
  } catch (error) {
    userList.innerHTML = `<p class="message error">${escapeHtml(error.message)}</p>`;
  }
}

userForm.addEventListener('submit', async event => {
  event.preventDefault();
  const button = userForm.querySelector('button');
  button.disabled = true;
  try {
    const payload = Object.fromEntries(new FormData(userForm));
    if (await updateUser('/api/usuarios', payload, 'POST')) userForm.reset();
  } finally {
    button.disabled = false;
  }
});

async function updateUser(path, payload, method = 'PATCH') {
  userAdminMessage.textContent = 'Guardando…';
  userAdminMessage.classList.remove('error');
  try {
    const response = await apiFetch(path, {
      method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.mensaje || 'No se pudo actualizar el usuario.');
    userAdminMessage.textContent = method === 'POST' ? 'Usuario creado.' : 'Usuario actualizado.';
    await loadUsers();
    return true;
  } catch (error) {
    userAdminMessage.textContent = error.message;
    userAdminMessage.classList.add('error');
  }
}

function updateUserRole(id, rol) { updateUser(`/api/usuarios/${id}/rol`, { rol }); }
function updateUserStatus(id, activo) { updateUser(`/api/usuarios/${id}/estado`, { activo }); }

async function resetUserPassword(id, username) {
  const password = prompt(`Nueva contraseña para ${username} (mínimo 8 caracteres):`);
  if (password === null) return;
  await updateUser(`/api/usuarios/${id}/contrasena`, { password });
}

passwordForm.addEventListener('submit', async event => {
  event.preventDefault();
  passwordMessage.textContent = 'Actualizando…';
  passwordMessage.classList.remove('error');
  try {
    const response = await apiFetch('/api/usuarios/mi-contrasena', {
      method: 'PATCH', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(Object.fromEntries(new FormData(passwordForm)))
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.mensaje || 'No se pudo cambiar la contraseña.');
    endSession('Contraseña actualizada. Inicia sesión con tu nueva contraseña.');
  } catch (error) {
    passwordMessage.textContent = error.message;
    passwordMessage.classList.add('error');
  }
});

function editProduct(product) {
  fields.id.value = product.id;
  fields.nombre.value = product.nombre;
  fields.categoria.value = product.categoria || '';
  fields.precio.value = product.precio;
  fields.existencias.value = product.existencias;
  formTitle.textContent = 'Editar producto';
  formMode.textContent = 'Edición';
  saveButton.textContent = 'Guardar cambios';
  cancelButton.classList.remove('hidden');
  fields.nombre.focus();
  showMessage('Editando producto.');
}

function resetForm() {
  form.reset();
  fields.id.value = '';
  formTitle.textContent = 'Registrar producto';
  formMode.textContent = 'Nuevo';
  saveButton.textContent = 'Guardar producto';
  cancelButton.classList.add('hidden');
  showMessage('');
}

form.addEventListener('submit', async event => {
  event.preventDefault();
  const id = fields.id.value;
  const payload = { nombre: fields.nombre.value.trim(), categoria: fields.categoria.value.trim(), precio: Number(fields.precio.value), existencias: Number(fields.existencias.value) };
  const previous = catalog.find(item => item.id === id);
  if (previous && payload.existencias > previous.existencias &&
      !confirm('Aumentar el stock manualmente dejará el costo promedio pendiente. Para conservarlo, usa Proveedores y compras. ¿Continuar con el ajuste?')) return;
  const url = id ? `/api/productos/${id}` : '/api/productos';
  const method = id ? 'PUT' : 'POST';
  saveButton.disabled = true;
  showMessage('Guardando…');
  try {
    const response = await apiFetch(url, { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.mensaje || 'No se pudo guardar el producto.');
    resetForm();
    showMessage(id ? 'Producto actualizado.' : 'Producto registrado.');
    await Promise.all([loadProducts(), loadDashboard(), loadPurchases()]);
  } catch (error) {
    showMessage(error.message, true);
  } finally {
    saveButton.disabled = false;
  }
});

cancelButton.addEventListener('click', resetForm);
const cart = new Map();
const cartList = document.querySelector('#carrito');
const checkout = document.querySelector('#cobro-form');
const cash = document.querySelector('#recibido');
const confirmSale = document.querySelector('#cobrar');
const checkoutFields = document.querySelector('#cobro-campos');
let charging = false;
let totalCents = 0;
let validCart = false;

function cents(amount) {
  return Math.round((Number(amount) + Number.EPSILON) * 100);
}

function saleNotice(text, error = false) {
  lastTicket.replaceChildren();
  saleMessage.textContent = text;
  saleMessage.classList.toggle('error', error);
}

function resetCart() {
  cart.clear();
  saleForm.reset();
  checkout.reset();
  saleNotice('');
  renderCart();
}

function renderPayment() {
  const change = cents(cash.value) - totalCents;
  const short = cash.value !== '' && change < 0;
  document.querySelector('#venta-total').textContent = formatPrice(totalCents / 100);
  document.querySelector('#cambio-label').textContent = short ? 'Faltan' : 'Cambio';
  const output = document.querySelector('#cambio');
  output.textContent = formatPrice(cash.value ? Math.abs(change) / 100 : 0);
  output.classList.toggle('short', short);
  confirmSale.disabled = charging || !validCart || !!cartList.querySelector('input:invalid') || !cash.validity.valid || change < 0;
}

function renderCart() {
  totalCents = 0;
  validCart = cart.size > 0;
  cartList.replaceChildren();
  for (const [id, quantity] of cart) {
    const product = catalog.find(item => item.id === id);
    const name = escapeHtml(product?.nombre || 'Producto no disponible');
    const stock = product?.existencias ?? 0;
    const subtotal = cents(product?.precio ?? 0) * quantity;
    totalCents += subtotal;
    if (quantity > stock || subtotal <= 0) validCart = false;
    const row = document.createElement('div');
    row.className = 'cart-row';
    row.innerHTML = `<div class="cart-line"><strong>${name}</strong><strong>${formatPrice(subtotal / 100)}</strong></div>
      <div class="cart-line"><input type="number" aria-label="Cantidad de ${name}" min="1" max="${stock}" step="1" required value="${quantity}">
      <small>${formatPrice(product?.precio ?? 0)} c/u</small>
      <button type="button" class="button edit" aria-label="Quitar ${name}">Quitar</button></div>
      ${quantity > stock ? `<small class="short">Disponibles: ${stock}. Ajusta la cantidad.</small>` : ''}`;
    const input = row.querySelector('input');
    input.addEventListener('input', () => {
      saleNotice('');
      if (!input.validity.valid) {
        confirmSale.disabled = true;
        return;
      }
      const next = input.valueAsNumber;
      totalCents += cents(product.precio) * (next - cart.get(id));
      cart.set(id, next);
      row.querySelector('.cart-line strong:last-child').textContent = formatPrice(cents(product.precio) * next / 100);
      row.querySelector('.short')?.remove();
      validCart = [...cart].every(([key, qty]) => {
        const item = catalog.find(entry => entry.id === key);
        return item && item.existencias >= qty && cents(item.precio) > 0;
      });
      renderPayment();
    });
    row.querySelector('button').addEventListener('click', () => {
      cart.delete(id);
      if (!cart.size) cash.value = '';
      saleNotice('');
      renderCart();
    });
    cartList.append(row);
  }
  if (!cart.size) cartList.textContent = 'El carrito está vacío.';
  renderPayment();
}

cash.addEventListener('input', renderPayment);
saleForm.addEventListener('submit', event => {
  event.preventDefault();
  if (charging) return;
  const product = catalog.find(item => item.id === saleProduct.value);
  if (!product) return saleNotice('Selecciona un producto.', true);
  const quantity = (cart.get(product.id) || 0) + saleQuantity.valueAsNumber;
  if (quantity > product.existencias) {
    return saleNotice(`Solo hay ${product.existencias} disponibles de ${product.nombre}.`, true);
  }
  cart.set(product.id, quantity);
  saleQuantity.value = '1';
  saleNotice('');
  renderCart();
});

checkout.addEventListener('submit', async event => {
  event.preventDefault();
  if (charging || confirmSale.disabled) return;
  const payload = {
    articulos: [...cart].map(([productoId, cantidad]) => ({ productoId, cantidad })),
    recibido: cash.valueAsNumber,
    totalEsperado: totalCents / 100
  };
  charging = true;
  checkoutFields.disabled = true;
  saleForm.querySelector('button').disabled = true;
  saleNotice('Registrando venta…');
  try {
    const response = await apiFetch('/api/ventas/carrito', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
    });
    const body = await response.json();
    if (!response.ok) {
      saleNotice(body.mensaje || 'No se pudo registrar la venta.', true);
      if (currentUser) await loadProducts();
      return;
    }
    resetCart();
    saleNotice(`Venta registrada por ${formatPrice(body.total)}. Cambio: ${formatPrice(body.cambio)}.`);
    lastTicket.append(ticketActions(body.id));
    await Promise.all([loadProducts(), loadSales(), loadDashboard(), loadPurchases()]);
  } catch {
    saleNotice('No se pudo confirmar el cobro. Revisa el historial antes de intentarlo de nuevo.', true);
  } finally {
    charging = false;
    checkoutFields.disabled = false;
    saleForm.querySelector('button').disabled = false;
    renderPayment();
  }
});

filterForm.addEventListener('submit', event => { event.preventDefault(); loadSales(); });
document.querySelector('#clear-filters').addEventListener('click', () => { filterForm.reset(); loadSales(); });

const dashboard = document.querySelector('#dashboard');
const dashboardBody = document.querySelector('#dashboard-body');
const refreshPanel = document.querySelector('#refresh-panel');
const exportReport = document.querySelector('#export-report');
const reportFrom = document.querySelector('#report-desde');
const reportTo = document.querySelector('#report-hasta');
let panelVersion = 0;

function localDay(iso, options) {
  return new Date(iso + 'T12:00:00Z').toLocaleDateString('es-MX', { ...options, timeZone: 'America/Mexico_City' });
}

function renderDashboard({ dias, destacados, alertas }) {
  const today = dias.at(-1);
  const max = Math.max(0, ...dias.map(day => day.ingresos));
  const week = dias.reduce((sum, day) => sum + cents(day.ingresos), 0) / 100;
  const pending = dias.reduce((sum, day) => sum + day.unidadesSinCosto, 0);
  const profit = dias.reduce((sum, day) => sum + day.utilidadBruta, 0);
  const metrics = [
    ['Ingresos de hoy', formatPrice(today.ingresos)],
    ['Ventas de hoy', today.operaciones],
    ['Unidades de hoy', today.unidades],
    ['Productos con stock bajo', alertas.length]
  ];
  const bars = dias.map(day => {
    const label = day === today ? 'Hoy' : localDay(day.fecha, { weekday: 'short', day: 'numeric' });
    const width = max ? day.ingresos / max * 100 : 0;
    return `<li><span>${label}</span>
      <span class="track" aria-hidden="true"><span style="width:${width}%"></span></span>
      <strong>${formatPrice(day.ingresos)}</strong></li>`;
  }).join('');
  const ranking = destacados.map((item, index) => `<li>
    <span class="rank">${index + 1}</span><div>${escapeHtml(item.nombre)}
    <div class="track" aria-hidden="true"><span style="width:${100 * item.unidades / destacados[0].unidades}%"></span></div></div>
    <strong>${item.unidades} u.</strong></li>`).join('');
  const alerts = alertas.slice(0, 4).map(item => `<li>
    <span>${escapeHtml(item.nombre)}</span>
    <strong>${item.existencias ? item.existencias + ' en stock' : 'Agotado'}</strong>
    <small>Mínimo ${item.minimo}</small></li>`).join('');
  dashboardBody.innerHTML = `
    <div class="metrics">${metrics.map(([label, value]) => `<div><span>${label}</span><strong>${value}</strong></div>`).join('')}</div>
    <div class="profit">
      <span>Utilidad bruta de hoy <strong>${today.unidadesSinCosto ? 'Pendiente' : formatPrice(today.utilidadBruta)}</strong></span>
      <span>Últimos 7 días <strong>${pending ? 'Pendiente' : formatPrice(profit)}</strong></span>
      <small>${pending ? pending + (pending === 1 ? ' unidad vendida' : ' unidades vendidas') + ' sin costo registrado en los últimos 7 días.' : 'Ingresos menos el costo de los artículos vendidos, antes de gastos.'}</small>
    </div>
    <div class="panel-charts">
      <section><h3>Ingresos diarios</h3><p>Últimos 7 días · ${formatPrice(week)} MXN</p>
        <ul class="daily-bars">${bars}</ul></section>
      <section><h3>Más vendidos</h3><p>Unidades en los últimos 7 días</p>
        ${ranking ? `<ol class="ranking">${ranking}</ol>` : '<p class="panel-empty">Aún no hay ventas en estos días.</p>'}</section>
      <section><h3>Por reponer</h3><p>Existencias al mínimo o por debajo</p>
        ${alerts ? `<ul class="stock-alerts">${alerts}</ul>
        <button type="button" id="open-low-stock" class="button secondary">Ver en inventario (${alertas.length})</button>`
        : '<p class="panel-empty">No hay alertas de inventario.</p>'}</section>
    </div>`;
  document.querySelector('#panel-date').textContent =
    localDay(today.fecha, { day: 'numeric', month: 'long', year: 'numeric' }) + ' · CDMX';
  document.querySelector('#open-low-stock')?.addEventListener('click', async () => {
    await loadProducts();
    searchProduct.value = '';
    categoryFilter.value = '';
    lowStockFilter.checked = true;
    renderCatalog();
    lowStockFilter.focus({ preventScroll: true });
    document.querySelector('.catalog-panel').scrollIntoView({ block: 'start' });
  });
}

async function loadDashboard() {
  if (currentUser?.rol !== 'ADMIN') return;
  const version = ++panelVersion;
  refreshPanel.disabled = true;
  dashboardBody.setAttribute('aria-busy', 'true');
  try {
    const response = await apiFetch('/api/panel');
    if (!response.ok) throw new Error();
    const data = await response.json();
    if (version === panelVersion) renderDashboard(data);
  } catch {
    if (version === panelVersion) dashboardBody.textContent = 'No se pudo cargar el panel. Pulsa Actualizar para reintentar.';
  } finally {
    if (version === panelVersion) {
      refreshPanel.disabled = false;
      dashboardBody.removeAttribute('aria-busy');
    }
  }
}

refreshPanel.addEventListener('click', () => { loadDashboard(); loadPurchases(); });
exportReport.addEventListener('click', async () => {
  const params = new URLSearchParams();
  if (reportFrom.value) params.set('desde', reportFrom.value);
  if (reportTo.value) params.set('hasta', reportTo.value);
  exportReport.disabled = true;
  try {
    const response = await apiFetch(`/api/reportes/exportar?${params}`);
    if (!response.ok) {
      const body = await response.json().catch(() => ({}));
      throw new Error(body.mensaje || 'No se pudo generar el Excel.');
    }
    const blobUrl = URL.createObjectURL(await response.blob());
    const link = document.createElement('a');
    link.href = blobUrl;
    link.download = (response.headers.get('content-disposition')?.match(/filename="?([^";]+)"?/)?.[1]) || 'reporte-punto-papel.xlsx';
    link.click();
    setTimeout(() => URL.revokeObjectURL(blobUrl), 30000);
  } catch (error) {
    document.querySelector('#panel-date').textContent = error.message;
  } finally {
    exportReport.disabled = false;
  }
});

const purchases = document.querySelector('#purchases');
const supplierForm = document.querySelector('#supplier-form');
const cancelSupplier = document.querySelector('#cancel-supplier');
const purchaseForm = document.querySelector('#purchase-form');
const openingForm = document.querySelector('#opening-form');
const purchaseProduct = document.querySelector('#purchase-product');
const purchaseSupplier = document.querySelector('#purchase-supplier');
const purchaseMessage = document.querySelector('#purchase-message');
const supplierList = document.querySelector('#supplier-list');
const purchaseList = document.querySelector('#purchase-list');
let costItems = [];
let purchaseVersion = 0;

function purchaseNotice(text, error = false) {
  purchaseMessage.textContent = text;
  purchaseMessage.classList.toggle('error', error);
}

function editSupplier(supplier) {
  supplierForm.dataset.id = supplier?.id || '';
  supplierForm.elements.nombre.value = supplier?.nombre || '';
  supplierForm.elements.contacto.value = supplier?.contacto || '';
  supplierForm.querySelector('button').textContent = supplier ? 'Guardar cambios' : 'Agregar proveedor';
  cancelSupplier.classList.toggle('hidden', !supplier);
  if (supplier) supplierForm.elements.nombre.focus();
}

function clearPurchases() {
  purchaseVersion++;
  purchases.open = false;
  purchases.classList.add('hidden');
  costItems = [];
  editSupplier(null);
  purchaseForm.reset();
  openingForm.reset();
  for (const element of [purchaseSupplier, purchaseProduct, supplierList, purchaseList]) element.replaceChildren();
  purchaseNotice('');
  showCost();
  updatePurchaseTotal();
}

function showCost() {
  const item = costItems.find(entry => entry.id === purchaseProduct.value);
  const missing = item && item.existencias > 0 && item.costoPromedio == null;
  document.querySelector('#current-cost').textContent = !item ? 'Selecciona un producto del catálogo.'
    : `${item.existencias} en stock · ${missing ? 'Falta el costo inicial' : item.existencias === 0
      ? 'Sin existencias' : 'Costo promedio ' + formatPrice(item.costoPromedio)}`;
  openingForm.classList.toggle('hidden', !missing);
  purchaseForm.querySelector('button').disabled = !item || !!missing || purchaseSupplier.options.length < 2;
}

function updatePurchaseTotal() {
  const total = Number(purchaseForm.elements.cantidad.value) * cents(purchaseForm.elements.costo.value);
  document.querySelector('#purchase-total').value = formatPrice(total / 100);
}

async function purchaseApi(path, method = 'GET', payload) {
  const response = await apiFetch('/api/compras' + path, {
    method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
  });
  const data = response.status === 204 ? null : await response.json();
  if (!response.ok) throw new Error(data?.mensaje || 'No se pudo completar la operación.');
  return data;
}

async function loadPurchases(selectedSupplier = purchaseSupplier.value) {
  if (currentUser?.rol !== 'ADMIN' || !purchases.open) return;
  const version = ++purchaseVersion;
  try {
    const [suppliers, items, history] = await Promise.all([
      purchaseApi('/proveedores'), purchaseApi('/productos'), purchaseApi('')
    ]);
    if (version !== purchaseVersion) return;
    const selected = purchaseProduct.value;
    costItems = items;
    purchaseProduct.replaceChildren(new Option('Selecciona un producto', ''));
    for (const item of items) purchaseProduct.append(new Option(item.nombre + ' · ' + item.id.slice(0, 6), item.id));
    if (items.some(item => item.id === selected)) purchaseProduct.value = selected;
    purchaseSupplier.replaceChildren(new Option(suppliers.length ? 'Selecciona un proveedor' : 'Agrega un proveedor', ''));
    supplierList.replaceChildren();
    for (const supplier of suppliers) {
      purchaseSupplier.append(new Option(supplier.nombre, supplier.id));
      const row = document.createElement('div');
      row.className = 'purchase-row';
      row.innerHTML = `<div><strong>${escapeHtml(supplier.nombre)}</strong><small>${escapeHtml(supplier.contacto)}</small></div>
        <button type="button" class="button edit">Editar</button>`;
      row.querySelector('button').onclick = () => editSupplier(supplier);
      supplierList.append(row);
    }
    if (suppliers.some(s => s.id === selectedSupplier)) purchaseSupplier.value = selectedSupplier;
    showCost();
    purchaseList.innerHTML = history.length ? history.map(entry => `<div class="purchase-row">
      <div><strong>${escapeHtml(entry.producto)} · ${entry.cantidad} × ${formatPrice(entry.costoUnitario)}</strong>
      <small>${escapeHtml(entry.proveedor)} · ${new Date(entry.fecha).toLocaleString('es-MX', {timeZone: 'America/Mexico_City'})}</small></div>
      <strong>${formatPrice(entry.total)}</strong></div>`).join('') : 'Todavía no hay compras.';
  } catch {
    if (version === purchaseVersion) purchaseNotice('No se pudieron actualizar las compras. Cierra y abre la sección para reintentar.', true);
  }
}

purchases.addEventListener('toggle', () => { if (purchases.open) loadPurchases(); });
cancelSupplier.onclick = () => editSupplier(null);
purchaseProduct.onchange = () => {
  openingForm.reset();
  purchaseForm.elements.costo.value = '';
  purchaseForm.elements.cantidad.value = '';
  updatePurchaseTotal();
  showCost();
  purchaseNotice('');
};
purchaseForm.oninput = updatePurchaseTotal;

purchases.addEventListener('submit', async event => {
  event.preventDefault();
  if (purchases.hasAttribute('aria-busy')) return;
  const target = event.target;
  const productId = purchaseProduct.value;
  const session = currentUser;
  purchases.setAttribute('aria-busy', 'true');
  purchaseNotice('Guardando…');
  try {
    let supplierId = purchaseSupplier.value;
    if (target === supplierForm) {
      const id = target.dataset.id;
      const supplier = await purchaseApi('/proveedores' + (id ? '/' + id : ''), id ? 'PUT' : 'POST',
        Object.fromEntries(new FormData(target)));
      if (session !== currentUser) return;
      supplierId = supplier.id;
      editSupplier(null);
      purchaseNotice('Proveedor guardado.');
    } else {
      const initial = target === openingForm;
      const payload = { productoId: productId, costoUnitario: target.elements.costo.value };
      if (!initial) {
        payload.proveedorId = supplierId;
        payload.cantidad = target.elements.cantidad.value;
      }
      const result = await purchaseApi(initial ? '/costo-inicial' : '', initial ? 'PATCH' : 'POST', payload);
      if (session !== currentUser) return;
      target.reset();
      updatePurchaseTotal();
      purchaseNotice(initial ? 'Costo inicial guardado.' : `Compra registrada por ${formatPrice(result.total)}. Inventario actualizado.`);
      if (!initial) {
        if (fields.id.value === productId) resetForm();
        await Promise.all([loadProducts(), loadDashboard()]);
      }
    }
    await loadPurchases(supplierId);
  } catch (error) {
    if (session === currentUser) purchaseNotice(error.message, true);
  } finally {
    purchases.removeAttribute('aria-busy');
  }
});


const savedCredentials = sessionStorage.getItem('punto-papel-credentials');
const savedUser = sessionStorage.getItem('punto-papel-user');
if (savedCredentials && savedUser) {
  try {
    startSession(savedCredentials, JSON.parse(savedUser));
    loadProducts().then(loadSales);
  } catch (error) {
    endSession();
  }
}
