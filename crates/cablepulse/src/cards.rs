//! Fiches des câbles : un nom, ce que l'utilisateur sait du câble et ses
//! derniers tests, gardés d'un lancement à l'autre dans le dossier de
//! configuration (rien ne quitte la machine).

use std::io;
use std::time::{SystemTime, UNIX_EPOCH};

use cablepulse_audit::cable_test::{CableVerdict, Tone};
use cablepulse_model::Speed;
use serde::{Deserialize, Serialize};

use crate::prefs;

/// Tests gardés par câble : de quoi voir une usure, sans grossir sans fin.
const KEPT_TESTS: usize = 20;
/// Longueur maximale des textes saisis.
const MAX_TEXT: usize = 200;

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct CableTest {
    /// Secondes depuis 1970.
    pub time: u64,
    pub verdict: CableVerdict,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct Card {
    pub id: u64,
    pub name: String,
    /// Longueur, prix et remarques : saisie libre (« 2 m », « 12 € »).
    #[serde(default)]
    pub length: String,
    #[serde(default)]
    pub price: String,
    #[serde(default)]
    pub note: String,
    /// Meilleure vitesse jamais obtenue, même si le test est sorti de la liste.
    #[serde(default)]
    pub best_speed: Option<Speed>,
    /// Du plus ancien au plus récent.
    #[serde(default)]
    pub tests: Vec<CableTest>,
}

/// Une fiche et ce qu'on en déduit, pour l'interface.
#[derive(Debug, Serialize)]
pub struct CardView<'a> {
    #[serde(flatten)]
    card: &'a Card,
    best_label: Option<&'static str>,
    best_mbps: Option<u32>,
    /// Le dernier test est moins bon que le meilleur passé.
    worse: bool,
}

/// Ce que la fenêtre envoie pour créer ou modifier une fiche.
#[derive(Debug, Deserialize)]
pub struct Edit {
    /// Absent pour une nouvelle fiche (ou une fiche retrouvée par son nom).
    pub id: Option<u64>,
    pub name: String,
    #[serde(default)]
    pub length: Option<String>,
    #[serde(default)]
    pub price: Option<String>,
    #[serde(default)]
    pub note: Option<String>,
    /// Ranger le dernier test dans cette fiche.
    #[serde(default)]
    pub attach: bool,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum CardError {
    NoName,
    NameTaken,
    Unknown,
}

fn clean(text: &str) -> String {
    text.trim().chars().take(MAX_TEXT).collect()
}

fn same_name(a: &str, b: &str) -> bool {
    a.trim().to_lowercase() == b.trim().to_lowercase()
}

/// Crée ou modifie une fiche. `verdict` est rangé dans la fiche s'il est donné.
pub fn save_card(
    cards: &mut Vec<Card>,
    edit: Edit,
    verdict: Option<(u64, CableVerdict)>,
) -> Result<(), CardError> {
    let name = clean(&edit.name);
    if name.is_empty() {
        return Err(CardError::NoName);
    }
    let named = cards.iter().position(|c| same_name(&c.name, &name));
    let index = match edit.id {
        Some(id) => {
            let index = cards
                .iter()
                .position(|c| c.id == id)
                .ok_or(CardError::Unknown)?;
            if named.is_some_and(|other| other != index) {
                return Err(CardError::NameTaken);
            }
            index
        }
        None => named.unwrap_or_else(|| {
            let id = cards.iter().map(|c| c.id).max().unwrap_or(0) + 1;
            cards.push(Card {
                id,
                name: name.clone(),
                length: String::new(),
                price: String::new(),
                note: String::new(),
                best_speed: None,
                tests: Vec::new(),
            });
            cards.len() - 1
        }),
    };
    let card = &mut cards[index];
    card.name = name;
    for (field, value) in [
        (&mut card.length, edit.length),
        (&mut card.price, edit.price),
        (&mut card.note, edit.note),
    ] {
        if let Some(value) = value {
            *field = clean(&value);
        }
    }
    if let Some((time, verdict)) = verdict {
        let mbps = |s: Option<Speed>| s.map(Speed::mbps);
        if mbps(verdict.speed) > mbps(card.best_speed) {
            card.best_speed = verdict.speed;
        }
        card.tests.push(CableTest { time, verdict });
        let extra = card.tests.len().saturating_sub(KEPT_TESTS);
        card.tests.drain(..extra);
    }
    Ok(())
}

pub fn view(cards: &[Card]) -> Vec<CardView<'_>> {
    cards
        .iter()
        .map(|card| CardView {
            card,
            best_label: card.best_speed.map(Speed::label),
            best_mbps: card.best_speed.map(Speed::mbps),
            worse: worse(card),
        })
        .collect()
}

/// Le dernier test a une note générale moins bonne que le meilleur des
/// précédents : le câble s'use (ou la prise a changé).
fn worse(card: &Card) -> bool {
    let rank = |t: &CableTest| {
        t.verdict.scores.last().and_then(|s| match s.tone {
            Tone::Good => Some(2),
            Tone::Fair => Some(1),
            Tone::Bad => Some(0),
            Tone::Unknown => None,
        })
    };
    let Some((last, previous)) = card.tests.split_last() else {
        return false;
    };
    match (rank(last), previous.iter().filter_map(rank).max()) {
        (Some(last), Some(best)) => last < best,
        _ => false,
    }
}

pub fn now() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map_or(0, |d| d.as_secs())
}

/// Fiches enregistrées. Un fichier illisible est mis de côté, pas écrasé.
pub fn load() -> Vec<Card> {
    let Some(path) = prefs::file("cables.json") else {
        return Vec::new();
    };
    let Ok(text) = std::fs::read_to_string(&path) else {
        return Vec::new();
    };
    serde_json::from_str(&text).unwrap_or_else(|_| {
        let _ = std::fs::rename(&path, path.with_extension("illisible.json"));
        Vec::new()
    })
}

pub fn save(cards: &[Card]) -> io::Result<()> {
    prefs::write("cables.json", &cards)
}

#[cfg(test)]
mod tests {
    use super::*;
    use cablepulse_audit::Severity;
    use cablepulse_audit::cable_test::{Criterion, Outcome, Score};

    fn edit(id: Option<u64>, name: &str) -> Edit {
        Edit {
            id,
            name: name.to_owned(),
            length: None,
            price: None,
            note: None,
            attach: false,
        }
    }

    fn verdict(speed: Speed, tone: Tone) -> CableVerdict {
        CableVerdict {
            outcome: Outcome::Ok,
            severity: Severity::Info,
            title: "Essai".to_owned(),
            detail: String::new(),
            device: None,
            speed: Some(speed),
            scores: vec![Score::new(Criterion::Overall, "Note", tone, None)],
            facts: Vec::new(),
            advice: None,
        }
    }

    #[test]
    fn tests_gather_under_one_name() {
        let mut cards = Vec::new();
        save_card(
            &mut cards,
            edit(None, " Noir 2 m "),
            Some((1, verdict(Speed::Gen2x1, Tone::Good))),
        )
        .unwrap();
        save_card(
            &mut cards,
            edit(None, "noir 2 m"),
            Some((2, verdict(Speed::High, Tone::Fair))),
        )
        .unwrap();
        assert_eq!(cards.len(), 1);
        assert_eq!(cards[0].tests.len(), 2);
        assert_eq!(cards[0].best_speed, Some(Speed::Gen2x1));
        assert!(worse(&cards[0]));
    }

    #[test]
    fn editing_keeps_what_is_not_sent() {
        let mut cards = Vec::new();
        let mut first = edit(None, "Noir");
        first.length = Some("2 m".to_owned());
        save_card(&mut cards, first, None).unwrap();
        save_card(&mut cards, edit(None, "Blanc"), None).unwrap();
        save_card(&mut cards, edit(Some(1), "Noir tressé"), None).unwrap();
        assert_eq!(cards[0].name, "Noir tressé");
        assert_eq!(cards[0].length, "2 m");
        assert_eq!(
            save_card(&mut cards, edit(Some(1), "blanc"), None),
            Err(CardError::NameTaken)
        );
        assert_eq!(
            save_card(&mut cards, edit(Some(9), "Autre"), None),
            Err(CardError::Unknown)
        );
        assert_eq!(
            save_card(&mut cards, edit(None, "  "), None),
            Err(CardError::NoName)
        );
    }

    #[test]
    fn old_tests_leave_but_the_best_speed_stays() {
        let mut cards = Vec::new();
        for i in 0..30 {
            let speed = if i == 0 { Speed::Gen2x1 } else { Speed::High };
            save_card(
                &mut cards,
                edit(None, "Noir"),
                Some((i, verdict(speed, Tone::Good))),
            )
            .unwrap();
        }
        assert_eq!(cards[0].tests.len(), KEPT_TESTS);
        assert_eq!(cards[0].tests[0].time, 10);
        assert_eq!(cards[0].best_speed, Some(Speed::Gen2x1));
        assert!(!worse(&cards[0]));
        let json = serde_json::to_string(&cards).unwrap();
        assert_eq!(serde_json::from_str::<Vec<Card>>(&json).unwrap(), cards);
    }
}
