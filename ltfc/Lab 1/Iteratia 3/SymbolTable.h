#pragma once
#include <string>
#include <vector>
#include <ostream>

// Tabela de Simboluri organizata ca Arbore Binar de Cautare (ordine lexicografica)
class SymbolTable {
private:
    struct Node {
        std::string val;
        int pos;
        Node* left;
        Node* right;

        Node(const std::string& v, int p)
            : val(v), pos(p), left(nullptr), right(nullptr) {}
    };

    Node* root = nullptr;
    int nextPos = 1;
    std::vector<std::string> elementsByPos;

    void destroy(Node* node) {
        if (!node) return;
        destroy(node->left);
        destroy(node->right);
        delete node;
    }

    // Parcurgere in inordine pentru a vizita/salva nodurile in ordine lexicografica
    void inOrderSave(Node* node, std::ostream& os) const {
        if (!node) return;
        inOrderSave(node->left, os);
        os << node->pos << " " << node->val << "\n";
        inOrderSave(node->right, os);
    }

    void inOrderCollect(Node* node, std::vector<std::pair<int, std::string>>& out) const {
        if (!node) return;
        inOrderCollect(node->left, out);
        out.push_back({node->pos, node->val});
        inOrderCollect(node->right, out);
    }

public:
    SymbolTable() = default;

    ~SymbolTable() {
        destroy(root);
    }

    SymbolTable(const SymbolTable&) = delete;
    SymbolTable& operator=(const SymbolTable&) = delete;

    SymbolTable(SymbolTable&& other) noexcept
        : root(other.root), nextPos(other.nextPos), elementsByPos(std::move(other.elementsByPos)) {
        other.root = nullptr;
        other.nextPos = 1;
    }

    SymbolTable& operator=(SymbolTable&& other) noexcept {
        if (this != &other) {
            destroy(root);
            root = other.root;
            nextPos = other.nextPos;
            elementsByPos = std::move(other.elementsByPos);
            other.root = nullptr;
            other.nextPos = 1;
        }
        return *this;
    }

    // Inserare in arborele binar de cautare pe baza ordinii lexicografice a valorii
    int insert(const std::string& val) {
        if (!root) {
            int pos = nextPos++;
            root = new Node(val, pos);
            elementsByPos.push_back(val);
            return pos;
        }

        Node* curr = root;
        while (true) {
            if (val == curr->val) {
                return curr->pos;
            } else if (val < curr->val) {
                if (curr->left) {
                    curr = curr->left;
                } else {
                    int pos = nextPos++;
                    curr->left = new Node(val, pos);
                    elementsByPos.push_back(val);
                    return pos;
                }
            } else {
                if (curr->right) {
                    curr = curr->right;
                } else {
                    int pos = nextPos++;
                    curr->right = new Node(val, pos);
                    elementsByPos.push_back(val);
                    return pos;
                }
            }
        }
    }

    // Cautare in arborele binar de cautare dupa valoare: complexitate O(h)
    int position(const std::string& val) const {
        Node* curr = root;
        while (curr) {
            if (val == curr->val) return curr->pos;
            if (val < curr->val) curr = curr->left;
            else curr = curr->right;
        }
        return -1;
    }

    // Acces in Theta(1) pe baza pozitiei
    std::string get(int pos) const {
        return (pos >= 1 && pos <= static_cast<int>(elementsByPos.size())) ? elementsByPos[pos - 1] : "";
    }

    // Salvare in fisier/flux in ordine lexicografica (inordine)
    void save(std::ostream& os) const {
        inOrderSave(root, os);
    }

    // Returneaza elementele (pos, val) in ordine lexicografica
    std::vector<std::pair<int, std::string>> getElementsInOrder() const {
        std::vector<std::pair<int, std::string>> out;
        inOrderCollect(root, out);
        return out;
    }

    int size() const {
        return nextPos - 1;
    }
};
