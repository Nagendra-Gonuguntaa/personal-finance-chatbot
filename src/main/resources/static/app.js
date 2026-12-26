// The page's behaviour. It talks to the server in BillController and holds no rules about bills itself.
// Text from a bill is always added with textContent, never innerHTML, so a bill can't put its own code on the page.

const MAX_BYTES = 10 * 1024 * 1024;
const REMOVED = 'This answer was removed because a bill it used was deleted.';

const find = selector => document.querySelector(selector);
const messages = find('#messages');
const addButton = find('#add-button');
const askButton = find('#ask button');

// Which bills each answer rests on, so that deleting a bill also removes the answers that repeat its details.
const billsBehind = new Map();
const deletedIds = new Set();

/** Calls the server. A failure becomes an Error whose message can be shown as it is. */
async function call(path, options) {
  let response;
  try {
    response = await fetch(path, options);
  } catch {
    throw new Error("I can't reach the server. Check that the app is still running.");
  }
  if (response.ok) {
    return response.status === 204 ? null : response.json();
  }
  const problem = await response.json().catch(() => ({}));
  throw new Error(problem.detail || 'Something went wrong. Please try again.');
}

// --- Bills ---

async function showBills() {
  const bills = await call('api/bills');
  find('#bill-list').replaceChildren(...bills.map(billCard));
  setStatus(bills.length ? '' : 'None yet. Add a PDF or a JPEG photo to start.');
}

function billCard(bill) {
  const card = find('#bill-template').content.cloneNode(true).firstElementChild;
  for (const place of card.querySelectorAll('[data-field]')) {
    const value = bill[place.dataset.field];
    place.textContent = value ?? (place.dataset.field === 'biller' ? 'Biller not found' : 'not found');
    place.classList.toggle('missing', value === null);
  }
  const button = card.querySelector('.delete');
  button.setAttribute('aria-label', `Delete ${bill.fileName}`);
  button.addEventListener('click', () => confirmDelete(bill));
  return card;
}

function setStatus(text, isError = false) {
  const status = find('#bills-status');
  status.textContent = text;
  status.classList.toggle('error', isError);
}

async function addBill(file) {
  // The server checks this too. Checking here saves sending a big file for nothing.
  if (file.size > MAX_BYTES) {
    setStatus('That file is over 10 MB, which is too big for a bill.', true);
    return;
  }
  addButton.disabled = true;
  setStatus(`Reading ${file.name}…`);
  try {
    const form = new FormData();
    form.append('file', file);
    const bill = await call('api/bills', { method: 'POST', body: form });
    await showBills();
    setStatus(`Added ${bill.fileName}. Check that its details are right.`);
    find('#bill-list').lastElementChild.scrollIntoView({ block: 'nearest' });
  } catch (error) {
    setStatus(error.message, true);
  } finally {
    addButton.disabled = false;
  }
}

function confirmDelete(bill) {
  const dialog = find('#delete-dialog');
  find('#delete-text').textContent = `${bill.biller ?? 'This bill'} (${bill.fileName}) and everything stored about it `
    + 'will be removed, along with answers here that used it. This can\'t be undone.';
  dialog.returnValue = 'cancel';
  dialog.onclose = () => dialog.returnValue === 'delete' && deleteBill(bill);
  dialog.showModal();
}

async function deleteBill(bill) {
  try {
    await call(`api/bills/${bill.id}`, { method: 'DELETE' });
    deletedIds.add(bill.id);
    removeAnswersFromDeletedBills();
    await showBills();
    setStatus(`Deleted ${bill.fileName}.`);
  } catch (error) {
    setStatus(error.message, true);
  }
}

function removeAnswersFromDeletedBills() {
  for (const [message, ids] of billsBehind) {
    if (ids.some(id => deletedIds.has(id))) {
      message.className = 'message bot removed';
      message.replaceChildren(paragraph(REMOVED));
      billsBehind.delete(message);
    }
  }
}

// --- Chat ---

function paragraph(text, className = '') {
  const element = document.createElement('p');
  element.textContent = text;
  element.className = className;
  return element;
}

function addMessage(className, text) {
  const message = document.createElement('div');
  message.className = `message ${className}`;
  message.append(paragraph(text));
  messages.append(message);
  messages.scrollTop = messages.scrollHeight;
  return message;
}

function showAnswer(message, answer) {
  message.className = 'message bot';
  message.replaceChildren(paragraph(answer.text));
  if (answer.quote) {
    const quote = document.createElement('blockquote');
    quote.textContent = `“${answer.quote.replace(/\s+/g, ' ')}”`;
    message.append(quote);
  }
  if (answer.bills.length) {
    message.append(paragraph(`From ${answer.bills.map(bill => bill.fileName).join(', ')}`, 'source'));
    billsBehind.set(message, answer.bills.map(bill => bill.id));
    // Covers a bill that was deleted while this answer was on its way.
    removeAnswersFromDeletedBills();
  }
}

async function ask(question) {
  askButton.disabled = true;
  addMessage('you', question);
  const reply = addMessage('bot waiting', 'Looking at your bills…');
  try {
    showAnswer(reply, await call('api/questions', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ question }),
    }));
  } catch (error) {
    reply.className = 'message bot error';
    reply.replaceChildren(paragraph(error.message));
  } finally {
    askButton.disabled = false;
    messages.scrollTop = messages.scrollHeight;
  }
}

// --- Start ---

addButton.addEventListener('click', () => find('#file').click());
find('#file').addEventListener('change', event => {
  const [file] = event.target.files;
  if (file) {
    addBill(file);
  }
  event.target.value = ''; // So that choosing the same file again still counts as a change.
});

find('#ask').addEventListener('submit', event => {
  event.preventDefault();
  const question = find('#question').value.trim();
  if (question && !askButton.disabled) {
    find('#question').value = '';
    ask(question);
  }
});

find('#suggestions').addEventListener('click', event => {
  if (event.target.matches('button') && !askButton.disabled) {
    ask(event.target.textContent);
  }
});

addMessage('bot', 'Hello! Add a bill, then ask me about it. You can also ask about all your bills together.');
showBills().catch(error => setStatus(error.message, true));
