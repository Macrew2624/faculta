#include <iostream>
using namespace std;
int main()
{
    int a;
    int b;
    double produs;
    double cat;
    cin >> a;
    cin >> b;
    if (a > b)
    {
        produs = a * b;
        cat = a / b;
    }
    else
    {
        produs = a * b;
        cat = b / a;
    }
    double result;
    result = produs - cat;
    cout << produs;
    return 0;
}