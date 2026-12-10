(() => {
  const grid = document.getElementById('seasonGrid');
  if (!grid) return;
  const feedback = document.getElementById('scheduleFeedback');
  const toUnits = value => Math.round(Number(value) * 1000);
  const format = amount => (amount / 1000).toFixed(3);
  const sum = values => values.reduce((total, value) => total + value, 0);
  const budget = toUnits(grid.dataset.budget);
  const weekCount = grid.querySelectorAll('[data-week]').length;
  const weekCaps = (grid.dataset.weekCaps || '').split(',').filter(Boolean).map(toUnits);
  // High cap is latest available dam water / 12, rounded up to the next 0.001 MCM.
  // A separate season budget check prevents rounding from allocating extra water.
  const highCap = weekCount ? Math.max(...weekCaps) : 0;
  const rows = Array.from(grid.tBodies[0].rows, element => {
    const fields = Array.from(element.querySelectorAll('input'));
    const plan = fields.map(field => toUnits(field.value));
    return { element, fields, plan, target: sum(plan), approved: toUnits(element.dataset.approved) };
  });

  function updateTotals() {
    const weekly = Array(weekCount).fill(0);
    let unmet = 0;
    for (const row of rows) {
      row.plan.forEach((amount, week) => { weekly[week] += amount; });
      const planned = sum(row.plan);
      row.element.querySelector('[data-planned]').textContent = format(planned);
      const unmetCell = row.element.querySelector('[data-unmet]');
      const rowUnmet = Math.max(0, row.approved - planned);
      unmetCell.textContent = format(rowUnmet);
      unmetCell.classList.toggle('has-unmet', rowUnmet > 0);
      unmet += rowUnmet;
    }
    grid.querySelectorAll('[data-week]').forEach((cell, week) => {
      cell.textContent = format(weekly[week]);
      const cap = weekCaps[week] ?? highCap;
      cell.classList.toggle('over-week-cap', weekly[week] > cap);
      cell.title = 'High cap: ' + format(cap) + ' MCM';
    });
    document.getElementById('seasonPlanned').textContent = format(sum(weekly));
    const seasonUnmet = document.getElementById('seasonUnmet');
    seasonUnmet.textContent = format(unmet);
    seasonUnmet.classList.toggle('has-unmet', unmet > 0);
  }

  function allocateTargets(targets, total) {
    const targetSum = sum(targets);
    if (!targetSum || !total) return targets.map(() => 0);
    const out = targets.map(value => Math.floor(total * value / targetSum));
    let remainder = total - sum(out);
    const order = targets.map((value, index) => ({ index, fraction: (total * value) % targetSum }))
      .sort((a, b) => b.fraction - a.fraction || a.index - b.index);
    for (let i = 0; remainder > 0; i++, remainder--) out[order[i % order.length].index]++;
    return out;
  }

  function distributeEvenly(total, capacities) {
    const slots = capacities.length;
    const values = Array(slots).fill(0);
    let left = total;
    let active = values.map((_, index) => index);
    while (left > 0 && active.length) {
      const each = Math.max(1, Math.floor(left / active.length));
      const next = [];
      for (const index of active) {
        const add = Math.min(each, capacities[index] - values[index], left);
        if (add > 0) { values[index] += add; left -= add; }
        if (values[index] < capacities[index]) next.push(index);
      }
      if (next.length === active.length && each === 0) break;
      active = next;
    }
    return values;
  }

  function spreadRows(rowTargets, columnTargets) {
    const matrix = rowTargets.map(() => Array(columnTargets.length).fill(0));
    const columnLeft = columnTargets.slice();
    rowTargets.forEach((target, row) => {
      let left = target;
      let active = columnLeft.map((room, week) => room > 0 ? week : -1).filter(week => week >= 0);
      while (left > 0 && active.length) {
        const each = Math.max(1, Math.floor(left / active.length));
        const next = [];
        for (const week of active) {
          const add = Math.min(each, columnLeft[week], left);
          matrix[row][week] += add;
          columnLeft[week] -= add;
          left -= add;
          if (columnLeft[week] > 0) next.push(week);
        }
        active = next;
      }
    });
    // Fill any unit-rounding gaps without exceeding a column target.
    for (let week = 0; week < columnTargets.length; week++) {
      for (let row = 0; row < rowTargets.length && columnLeft[week] > 0; row++) {
        const rowUsed = sum(matrix[row]);
        const add = Math.min(columnLeft[week], rowTargets[row] - rowUsed);
        if (add > 0) { matrix[row][week] += add; columnLeft[week] -= add; }
      }
    }
    return matrix;
  }

  function commit(row, week) {
    const field = row.fields[week];
    const code = row.element.cells[0].textContent.trim();
    const amount = toUnits(field.value);
    const previousPlans = rows.map(item => item.plan.slice());
    const priorRowTotal = sum(row.plan.slice(0, week));
    const currentWeekOthers = sum(rows.filter(item => item !== row).map(item => item.plan[week]));
    const maxAmount = Math.max(0, Math.min(row.approved - priorRowTotal,
      (weekCaps[week] ?? highCap) - currentWeekOthers,
      budget - sum(rows.flatMap(item => item.plan.filter((_, index) => index < week)))));
    if (!field.validity.valid || !Number.isSafeInteger(amount) || amount < 0 || amount > maxAmount) {
      field.value = format(row.plan[week]);
      feedback.textContent = 'WUA ' + code + ', week ' + (week + 1) + ': enter 0 to ' +
        format(maxAmount) + ' MCM. The weekly high cap is ' + format(highCap) + ' MCM.';
      return;
    }
    if (amount === row.plan[week]) return;

    row.plan[week] = amount;
    const fixedTotal = sum(rows.flatMap(item => item.plan.slice(0, week + 1)));
    const fixedWeekTotals = Array(week + 1).fill(0);
    rows.forEach(item => item.plan.slice(0, week + 1).forEach((value, index) => { fixedWeekTotals[index] += value; }));
    const fixedRowTotals = rows.map(item => sum(item.plan.slice(0, week + 1)));
    if (fixedTotal > budget || fixedWeekTotals.some((value, index) => value > (weekCaps[index] ?? highCap)) ||
        fixedRowTotals.some((value, index) => value > rows[index].approved)) {
      rows.forEach((item, index) => { item.plan = previousPlans[index]; });
      field.value = format(row.plan[week]);
      feedback.textContent = 'That edit would exceed the approved demand, season water budget, or weekly high cap of ' + format(highCap) + ' MCM.';
      return;
    }

    const futureWeeks = weekCount - week - 1;
    let changedWeeks = [];
    if (futureWeeks > 0) {
      const residualTargets = rows.map((item, index) =>
        Math.max(0, Math.min(item.approved, Math.max(item.target, fixedRowTotals[index])) - fixedRowTotals[index]));
      const futureCapacity = futureWeeks * highCap;
      const totalFuture = Math.min(sum(residualTargets), futureCapacity, Math.max(0, budget - fixedTotal));
      const rowTargets = allocateTargets(residualTargets, totalFuture);
      const columnTargets = distributeEvenly(totalFuture, weekCaps.slice(week + 1));
      const regenerated = spreadRows(rowTargets, columnTargets);
      rows.forEach((item, index) => {
        for (let later = week + 1; later < weekCount; later++) {
          const value = regenerated[index][later - week - 1] || 0;
          if (value !== item.plan[later]) changedWeeks.push(later + 1);
          item.plan[later] = value;
          item.fields[later].value = format(value);
          delete item.fields[later].dataset.edited;
        }
      });
    } else {
      rows.forEach(item => {
        for (let later = week + 1; later < weekCount; later++) item.plan[later] = 0;
      });
    }
    field.value = format(amount);
    field.dataset.edited = '';
    updateTotals();
    const unmet = rows.reduce((total, item) => total + Math.max(0, item.approved - sum(item.plan)), 0);
    const adjusted = [...new Set(changedWeeks)].sort((a, b) => a - b);
    const message = adjusted.length ? ' Adjusted later weeks ' + adjusted.join(', ') + ' within the weekly cap.'
      : ' No later-week capacity was available.';
    feedback.textContent = 'WUA ' + code + ': week ' + (week + 1) + ' updated.' + message +
      (unmet > 0 ? ' Unmet demand: ' + format(unmet) + ' MCM.' : '');
  }

  for (const row of rows) {
    row.fields.forEach((field, week) => {
      field.addEventListener('focus', () => field.select());
      field.addEventListener('change', () => commit(row, week));
      field.addEventListener('keydown', event => {
        if (event.key === 'Enter') { event.preventDefault(); field.blur(); }
      });
    });
  }
  document.getElementById('wrd-save-plan')?.addEventListener('submit', () => {
    rows.forEach(row => row.fields.forEach((field, week) => {
      if (field.value.trim() === '') { field.value = '0'; field.dispatchEvent(new Event('change', { bubbles: true })); }
    }));
  });
  updateTotals();
})();
