import { useState } from 'react';
import { Sparkles } from 'lucide-react';
import { api } from '../api/client.js';
import { useAction, useApi, useNow } from '../lib/hooks.js';
import { money } from '../lib/format.js';
import { useToast } from '../state.jsx';
import { FoodCard } from '../components/FoodCard.jsx';
import { FoodSheet } from '../components/FoodSheet.jsx';
import { Button, Empty, Errata, Field } from '../components/ui.jsx';

const BUDGETS = [5, 8, 12, 20];

/** AI feature 1: pick a meal from the food on the board (free food included), within a budget. */
export function MealPlanner() {
  const toast = useToast();
  const now = useNow();
  const [budget, setBudget] = useState('8');
  const [plan, setPlan] = useState(null);
  const [openId, setOpenId] = useState(null);
  const action = useAction();
  const { data: mine, reload: reloadMine } = useApi('/api/mine', null, { refreshMs: 0 });

  async function ask(e) {
    e?.preventDefault();
    const res = await action.run(() => api('POST', '/api/ai-meal', { budget }));
    if (res) setPlan(res);
  }
  const shown = plan?.picks.find((i) => i.id === openId) || null;

  return (
    <div className="meal">
      <header className="large-title">
        <h1>Meal planner</h1>
        <p className="large-title-lede">
          Say what you can spend. The AI picks a balanced meal from the food on the board now, free food included, and
          stays within your budget.
        </p>
      </header>

      <form className="meal-form" onSubmit={ask} noValidate>
        <Field label="Budget (RM)" hint="RM1 to RM100">
          {(id) => (
            <div className="budget">
              <span className="budget-unit" aria-hidden="true">
                RM
              </span>
              <input
                id={id}
                className="input input-money"
                inputMode="decimal"
                value={budget}
                onChange={(e) => setBudget(e.target.value.replace(/[^\d.]/g, ''))}
              />
            </div>
          )}
        </Field>
        <div className="chips" role="group" aria-label="Quick budgets">
          {BUDGETS.map((b) => (
            <button key={b} type="button" className="chip" aria-pressed={budget === String(b)} onClick={() => setBudget(String(b))}>
              RM{b}
            </button>
          ))}
        </div>
        <Button type="submit" variant="primary" size="l" busy={action.busy}>
          <Sparkles size={18} aria-hidden="true" />
          Suggest a meal
        </Button>
      </form>

      <Errata error={action.error} onClose={() => action.setError(null)} />

      {plan && (
        <section className="block" aria-labelledby="plan-title" aria-live="polite">
          <div className="plan-head">
            <h2 id="plan-title" className="block-title">
              {plan.summary}
            </h2>
            <span className={`source${plan.fromAI ? ' is-ai' : ''}`}>{plan.fromAI ? 'Picked by AI' : 'Offline fallback'}</span>
          </div>
          {!plan.fromAI && plan.fallbackReason && (
            <p className="muted small">
              The AI was not used ({plan.fallbackReason}), so Java picked the cheapest items that fit, cheapest first.
            </p>
          )}
          {plan.fromAI && plan.aiText && <blockquote className="ai-text">{plan.aiText}</blockquote>}
          {plan.picks.length === 0 ? (
            <Empty title="Nothing fits that budget">Try a higher budget, or check back after 4 pm when stalls share more food.</Empty>
          ) : (
            <>
              <ul className="cards">
                {plan.picks.map((item) => (
                  <FoodCard key={item.id} item={item} now={now} onOpen={(it) => setOpenId(it.id)} />
                ))}
              </ul>
              <p className="plan-total">
                Total <strong>{money(plan.total)}</strong> · {money(plan.left)} left of {money(plan.budget)}
              </p>
            </>
          )}
        </section>
      )}

      <FoodSheet
        item={shown}
        now={now}
        me={mine?.student}
        onClose={() => setOpenId(null)}
        onReserved={(res) => {
          toast(`Reserved. Your pickup code is ${res.reservation.code}.`);
          reloadMine();
        }}
      />
    </div>
  );
}
