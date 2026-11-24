import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './styles.css';

const API_URL = import.meta.env.VITE_API_URL || '/api';

const emptyDish = { name: '', description: '', price: '' };

function App() {
  const [dishes, setDishes] = useState([]);
  const [form, setForm] = useState(emptyDish);
  const [editingId, setEditingId] = useState(null);
  const [error, setError] = useState('');

  async function readError(response) {
    const contentType = response.headers.get('content-type') || '';
    if (contentType.includes('application/json')) {
      const body = await response.json();
      return body.message || 'Request failed';
    }
    return (await response.text()) || 'Request failed';
  }

  async function loadDishes() {
    try {
      const response = await fetch(`${API_URL}/dishes`);
      if (!response.ok) throw new Error(await readError(response));
      setDishes(await response.json());
      setError('');
    } catch (exception) {
      setError(exception.message);
    }
  }

  useEffect(() => {
    loadDishes();
  }, []);

  function changeField(event) {
    setForm({ ...form, [event.target.name]: event.target.value });
  }

  async function submit(event) {
    event.preventDefault();

    const payload = {
      name: form.name,
      description: form.description,
      price: Number(form.price)
    };

    const url = editingId ? `${API_URL}/dishes/${editingId}` : `${API_URL}/dishes`;
    const method = editingId ? 'PUT' : 'POST';

    try {
      const response = await fetch(url, {
        method,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      if (!response.ok) throw new Error(await readError(response));

      setForm(emptyDish);
      setEditingId(null);
      await loadDishes();
    } catch (exception) {
      setError(exception.message);
    }
  }

  function editDish(dish) {
    setEditingId(dish.id);
    setForm({ name: dish.name, description: dish.description || '', price: dish.price });
  }

  async function deleteDish(id) {
    try {
      const response = await fetch(`${API_URL}/dishes/${id}`, { method: 'DELETE' });
      if (!response.ok) throw new Error(await readError(response));
      await loadDishes();
    } catch (exception) {
      setError(exception.message);
    }
  }

  return (
    <main>
      <h1>Dishes</h1>

      {error && <p className="error">{error}</p>}

      <form onSubmit={submit}>
        <input name="name" placeholder="Name" value={form.name} onChange={changeField} required />
        <input name="description" placeholder="Description" value={form.description} onChange={changeField} />
        <input name="price" type="number" step="0.01" min="0" placeholder="Price" value={form.price} onChange={changeField} required />
        <button type="submit">{editingId ? 'Save' : 'Add dish'}</button>
        {editingId && <button type="button" onClick={() => { setEditingId(null); setForm(emptyDish); }}>Cancel</button>}
      </form>

      <table>
        <thead>
          <tr><th>Name</th><th>Description</th><th>Price</th><th>Actions</th></tr>
        </thead>
        <tbody>
          {dishes.map((dish) => (
            <tr key={dish.id}>
              <td>{dish.name}</td>
              <td>{dish.description}</td>
              <td>{Number(dish.price).toFixed(2)}</td>
              <td>
                <button onClick={() => editDish(dish)}>Edit</button>
                <button className="danger" onClick={() => deleteDish(dish.id)}>Delete</button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </main>
  );
}

createRoot(document.getElementById('root')).render(<App />);
