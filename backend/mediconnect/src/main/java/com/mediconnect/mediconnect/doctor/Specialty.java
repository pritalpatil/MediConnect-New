package com.mediconnect.mediconnect.doctor;
//  every doctor has a specialty. If we stored it as free text, one doctor might type "Cardiologist", another "cardiology" and another "Heart Doctor", and a search would miss most of them. A fixed list solves that.
public enum Specialty {
    GENERAL_PHYSICIAN,
    CARDIOLOGIST,
    DERMATOLOGIST,
    NEUROLOGIST,
    ORTHOPEDIC,
    PEDIATRICIAN,
    GASTROENTEROLOGIST,
    PULMONOLOGIST,
    ENT_SPECIALIST,
    PSYCHIATRIST
}
