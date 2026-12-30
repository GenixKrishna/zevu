//! Priority event manager for ZEVU Dynamic Island.
//!
//! Priority tiers (lower numeric value = higher urgency):
//! 1. Incoming calls
//! 2. Alarms and urgent events
//! 3. Active media
//! 4. Incoming notifications / messages
//! 5. Charging and battery
//! 6. Timers and background activities
//! 7. Default idle

use std::collections::VecDeque;

#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
#[repr(u8)]
pub enum EventKind {
    Call = 0,
    AlarmUrgent = 1,
    Media = 2,
    Notification = 3,
    Message = 4,
    Charging = 5,
    TimerActivity = 6,
    SystemStatus = 7,
    Idle = 8,
}

impl EventKind {
    pub fn from_code(code: i32) -> Self {
        match code {
            0 => EventKind::Call,
            1 => EventKind::AlarmUrgent,
            2 => EventKind::Media,
            3 => EventKind::Notification,
            4 => EventKind::Message,
            5 => EventKind::Charging,
            6 => EventKind::TimerActivity,
            7 => EventKind::SystemStatus,
            _ => EventKind::Idle,
        }
    }

    pub fn base_priority(self) -> i32 {
        match self {
            EventKind::Call => 100,
            EventKind::AlarmUrgent => 200,
            EventKind::Media => 300,
            EventKind::Notification => 400,
            EventKind::Message => 390, // slightly ahead of generic notifications
            EventKind::Charging => 500,
            EventKind::TimerActivity => 600,
            EventKind::SystemStatus => 550,
            EventKind::Idle => 900,
        }
    }
}

#[derive(Clone, Debug)]
pub struct IslandEntry {
    pub id: String,
    pub dedup_key: String,
    pub kind_code: i32,
    pub priority: i32,
    pub created_ms: i64,
    pub expires_ms: i64, // 0 = never expires automatically
    pub pinned: bool,
    pub urgent: bool,
}

pub struct PriorityEngine {
    entries: Vec<IslandEntry>,
    history: VecDeque<String>,
    active_id: Option<String>,
    manual_selected_id: Option<String>,
    max_entries: usize,
    max_history: usize,
}

impl PriorityEngine {
    pub fn new() -> Self {
        Self {
            entries: Vec::with_capacity(24),
            history: VecDeque::with_capacity(32),
            active_id: None,
            manual_selected_id: None,
            max_entries: 32,
            max_history: 32,
        }
    }

    pub fn push_event(
        &mut self,
        id: String,
        dedup_key: String,
        kind_code: i32,
        priority_override: i32,
        created_ms: i64,
        ttl_ms: i64,
        pinned: bool,
        urgent: bool,
    ) -> Option<String> {
        self.prune_expired(created_ms);

        let kind = EventKind::from_code(kind_code);
        let priority = if priority_override > 0 {
            priority_override
        } else {
            let mut p = kind.base_priority();
            if urgent {
                p = p.saturating_sub(150);
            }
            if pinned {
                p = p.saturating_sub(40);
            }
            p
        };

        let expires_ms = if ttl_ms > 0 {
            created_ms.saturating_add(ttl_ms)
        } else {
            0
        };

        // Deduplicate by exact id or non-empty dedup_key
        if let Some(pos) = self.entries.iter().position(|e| {
            e.id == id || (!dedup_key.is_empty() && e.dedup_key == dedup_key)
        }) {
            let existing = &mut self.entries[pos];
            existing.id = id.clone();
            existing.dedup_key = dedup_key;
            existing.kind_code = kind_code;
            existing.priority = priority;
            existing.created_ms = created_ms;
            existing.expires_ms = expires_ms;
            existing.pinned = pinned || existing.pinned;
            existing.urgent = urgent;
        } else {
            if self.entries.len() >= self.max_entries {
                // Evict lowest-priority non-pinned entry
                if let Some((evict_idx, _)) = self
                    .entries
                    .iter()
                    .enumerate()
                    .filter(|(_, e)| !e.pinned)
                    .max_by_key(|(_, e)| (e.priority, -e.created_ms))
                {
                    self.entries.remove(evict_idx);
                } else {
                    self.entries.remove(0);
                }
            }
            self.entries.push(IslandEntry {
                id: id.clone(),
                dedup_key,
                kind_code,
                priority,
                created_ms,
                expires_ms,
                pinned,
                urgent,
            });
        }

        // Urgent events (calls / alarms) always preempt manual selection
        if kind == EventKind::Call || kind == EventKind::AlarmUrgent || urgent {
            self.manual_selected_id = None;
        }

        self.recompute_active()
    }

    pub fn remove_event(&mut self, id: &str, now_ms: i64) -> Option<String> {
        self.prune_expired(now_ms);
        self.entries.retain(|e| e.id != id);
        if self.manual_selected_id.as_deref() == Some(id) {
            self.manual_selected_id = None;
        }
        if self.active_id.as_deref() == Some(id) {
            if self.history.len() >= self.max_history {
                self.history.pop_front();
            }
            self.history.push_back(id.to_string());
        }
        self.recompute_active()
    }

    pub fn set_pinned(&mut self, id: &str, pinned: bool, now_ms: i64) -> Option<String> {
        self.prune_expired(now_ms);
        if let Some(entry) = self.entries.iter_mut().find(|e| e.id == id) {
            entry.pinned = pinned;
            let base = EventKind::from_code(entry.kind_code).base_priority();
            entry.priority = base
                .saturating_sub(if entry.urgent { 150 } else { 0 })
                .saturating_sub(if pinned { 40 } else { 0 });
        }
        self.recompute_active()
    }

    pub fn cycle_event(&mut self, direction: i32, now_ms: i64) -> Option<String> {
        self.prune_expired(now_ms);
        if self.entries.is_empty() {
            self.active_id = None;
            self.manual_selected_id = None;
            return None;
        }
        self.sort_entries();
        let current_idx = self
            .active_id
            .as_ref()
            .and_then(|aid| self.entries.iter().position(|e| &e.id == aid))
            .unwrap_or(0);
        let len = self.entries.len() as i32;
        let step = if direction >= 0 { 1 } else { -1 };
        let next_idx = ((current_idx as i32 + step).rem_euclid(len)) as usize;
        let chosen = self.entries[next_idx].id.clone();
        self.manual_selected_id = Some(chosen.clone());
        self.active_id = Some(chosen.clone());
        Some(chosen)
    }

    pub fn clear_manual_selection(&mut self, now_ms: i64) -> Option<String> {
        self.prune_expired(now_ms);
        self.manual_selected_id = None;
        self.recompute_active()
    }

    pub fn prune_expired(&mut self, now_ms: i64) -> bool {
        let before = self.entries.len();
        self.entries
            .retain(|e| e.pinned || e.expires_ms == 0 || e.expires_ms > now_ms);
        let changed = self.entries.len() != before;
        if let Some(sel) = &self.manual_selected_id {
            if !self.entries.iter().any(|e| &e.id == sel) {
                self.manual_selected_id = None;
            }
        }
        if changed {
            self.recompute_active();
        }
        changed
    }

    pub fn get_active_id(&mut self, now_ms: i64) -> Option<String> {
        self.prune_expired(now_ms);
        self.recompute_active()
    }

    pub fn ordered_ids(&mut self, now_ms: i64) -> Vec<String> {
        self.prune_expired(now_ms);
        self.sort_entries();
        self.entries.iter().map(|e| e.id.clone()).collect()
    }

    pub fn active_count(&mut self, now_ms: i64) -> usize {
        self.prune_expired(now_ms);
        self.entries.len()
    }

    pub fn clear_all(&mut self) {
        self.entries.clear();
        self.manual_selected_id = None;
        self.active_id = None;
    }

    fn sort_entries(&mut self) {
        self.entries.sort_by(|a, b| {
            a.priority
                .cmp(&b.priority)
                .then_with(|| b.created_ms.cmp(&a.created_ms))
        });
    }

    fn recompute_active(&mut self) -> Option<String> {
        if self.entries.is_empty() {
            self.active_id = None;
            return None;
        }
        self.sort_entries();

        let top = &self.entries[0];
        // Never allow manual selection to hide an active urgent event (call/alarm/urgent)
        let top_is_critical =
            top.kind_code == 0 || top.kind_code == 1 || top.urgent;

        let chosen = if top_is_critical {
            self.manual_selected_id = None;
            top.id.clone()
        } else if let Some(ref manual) = self.manual_selected_id {
            if self.entries.iter().any(|e| &e.id == manual) {
                manual.clone()
            } else {
                self.manual_selected_id = None;
                top.id.clone()
            }
        } else {
            top.id.clone()
        };

        self.active_id = Some(chosen.clone());
        Some(chosen)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn incoming_call_preempts_media_and_restores() {
        let mut eng = PriorityEngine::new();
        assert_eq!(
            eng.push_event("music1".into(), "media".into(), 2, 0, 1000, 0, false, false),
            Some("music1".into())
        );
        assert_eq!(
            eng.push_event("notif1".into(), "n1".into(), 3, 0, 1500, 5000, false, false),
            Some("music1".into()) // media (300) beats normal notif (400)
        );
        assert_eq!(
            eng.push_event("call1".into(), "call".into(), 0, 0, 2000, 0, false, true),
            Some("call1".into())
        );
        assert_eq!(eng.remove_event("call1", 3000), Some("music1".into()));
    }

    #[test]
    fn deduplicates_notifications_with_same_key() {
        let mut eng = PriorityEngine::new();
        eng.push_event("n1".into(), "wa:alice".into(), 4, 0, 1000, 8000, false, false);
        eng.push_event("n2".into(), "wa:alice".into(), 4, 0, 1200, 8000, false, false);
        assert_eq!(eng.active_count(1300), 1);
        assert_eq!(eng.get_active_id(1300), Some("n2".into()));
    }

    #[test]
    fn manual_cycle_cannot_hide_urgent_call() {
        let mut eng = PriorityEngine::new();
        eng.push_event("m1".into(), "media".into(), 2, 0, 100, 0, false, false);
        eng.push_event("c1".into(), "chg".into(), 5, 0, 200, 0, false, false);
        assert_eq!(eng.cycle_event(1, 300), Some("c1".into()));
        assert_eq!(
            eng.push_event("call".into(), "call".into(), 0, 0, 400, 0, false, true),
            Some("call".into())
        );
    }

    #[test]
    fn expired_events_are_pruned_and_previous_restored() {
        let mut eng = PriorityEngine::new();
        eng.push_event("t1".into(), "timer".into(), 6, 0, 100, 0, false, false);
        eng.push_event("chg".into(), "chg".into(), 5, 0, 200, 3000, false, false);
        assert_eq!(eng.get_active_id(500), Some("chg".into()));
        assert_eq!(eng.get_active_id(4000), Some("t1".into()));
    }
}
