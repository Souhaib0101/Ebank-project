import { createServer } from 'node:http';
import { setTimeout as delay } from 'node:timers/promises';

export async function fakeTelegram() {
  const queue = [];
  const replies = [];
  const bot = { id: 100, is_bot: true, first_name: 'E-Bank Test', username: 'ebank_test_bot' };
  let update = 0;
  const server = createServer(async (request, response) => {
    const buffers = [];
    for await (const part of request) buffers.push(part);
    const raw = Buffer.concat(buffers).toString();
    const url = new URL(request.url, 'http://127.0.0.1');
    const data = raw.startsWith('{') ? JSON.parse(raw)
      : Object.fromEntries(raw ? new URLSearchParams(raw) : url.searchParams);
    const method = url.pathname.split('/').at(-1).toLowerCase();
    let result = true;
    if (method === 'getme') result = bot;
    else if (method === 'getupdates') {
      while (queue.length && queue[0].update_id < Number(data.offset ?? 0)) queue.shift();
      if (!queue.length) await delay(120);
      result = queue.slice(0, 30);
    } else if (method === 'sendmessage') {
      result = {
        message_id: replies.length + 1, date: Math.floor(Date.now() / 1000), from: bot,
        chat: { id: Number(data.chat_id), type: 'private' }, text: data.text, reply_markup: data.reply_markup,
      };
      replies.push(result);
    }
    response.writeHead(200, { 'Content-Type': 'application/json' });
    response.end(JSON.stringify({ ok: true, result }));
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  const user = id => ({ id, is_bot: false, first_name: `Fictif ${id}` });
  const chat = id => ({ id, type: 'private' });
  return {
    origin: `http://127.0.0.1:${server.address().port}`,
    count: () => replies.length,
    replyAfter: (index, id, pattern) => replies.slice(index).find(message => message.chat.id === id && pattern.test(message.text)),
    text(id, text) {
      const message = { message_id: ++update, date: Math.floor(Date.now() / 1000), from: user(id), chat: chat(id), text };
      if (text.startsWith('/')) message.entities = [{ type: 'bot_command', offset: 0, length: text.split(' ')[0].length }];
      queue.push({ update_id: update, message });
    },
    click(id, message, button = 0) {
      queue.push({ update_id: ++update, callback_query: {
        id: String(update), from: user(id), chat_instance: String(id), message,
        data: message.reply_markup.inline_keyboard[0][button].callback_data,
      } });
    },
    close: () => server.close(),
  };
}
